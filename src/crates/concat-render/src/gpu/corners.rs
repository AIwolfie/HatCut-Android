// SPDX-License-Identifier: AGPL-3.0-or-later

//! Four-point image placement. Move the final draw, so the image can extend
//! beyond its fitted rectangle without changing the clip transform.

use super::{Geometry, Vertex};
use std::collections::BTreeMap;

pub(super) fn pin(
    vertices: &mut Vec<Vertex>,
    quad: [Vertex; 6],
    geometry: &Geometry,
    values: &BTreeMap<String, f64>,
    width: u32,
    height: u32,
) {
    let value = |key: &str, fallback: f32| values.get(key).map_or(fallback, |v| *v as f32);
    let w = geometry.fitted.0 as f32 * geometry.scale.0;
    let h = geometry.fitted.1 as f32 * geometry.scale.1;
    let mx = (value("x", 50.0) / 100.0 - 0.5) * w;
    let my = (value("y", 50.0) / 100.0 - 0.5) * h;
    let hw = value("width", 60.0) * w / 200.0;
    let hh = value("height", 60.0) * h / 200.0;
    let (s, c) = value("rotation", 0.0).to_radians().sin_cos();
    let (sin, cos) = geometry.rotation.sin_cos();
    let place = |mut v: Vertex, x: f32, y: f32| {
        // Same two rotations as MaskPlace.screen in the editor.
        let dx = mx + x * hw * c - y * hh * s;
        let dy = my + x * hw * s + y * hh * c;
        let px = geometry.centre.0 + dx * cos - dy * sin;
        let py = geometry.centre.1 + dx * sin + dy * cos;
        v.position = [
            2.0 * px / width as f32 - 1.0,
            1.0 - 2.0 * py / height as f32,
            v.position[2],
        ];
        v
    };
    let mut a = place(quad[0], value("ax", -1.0), value("ay", -1.0));
    let mut b = place(quad[1], value("bx", 1.0), value("by", -1.0));
    let mut c = place(quad[4], value("cx", 1.0), value("cy", 1.0));
    let mut d = place(quad[2], value("dx", -1.0), value("dy", 1.0));

    // The source centre must map to the intersection of both diagonals.
    // Their division ratios give the clip-space W at each corner. The GPU
    // then interpolates one projective map across both triangles.
    let (t, u) = intersection(a, c, b, d);
    let interior = |v: f32| v > 0.0 && v < 1.0;
    if interior(t) && interior(u) {
        a.position[2] = 1.0 - t;
        c.position[2] = t;
        b.position[2] = 1.0 - u;
        d.position[2] = u;
    }
    let count = (value("pins", 0.0) as usize).min(60);
    if count > 0 {
        let anchors = [a, b, c, d];
        let mut ring = Vec::with_capacity(count + 4);
        let mut i = 0;
        for edge in 0..4 {
            let from = anchors[edge];
            let to = anchors[(edge + 1) % 4];
            ring.push(from);
            while i < count {
                let t = value(&format!("pins.{i}.t"), 4.0) - edge as f32;
                if t >= 1.0 {
                    break;
                }
                if t > 0.0 {
                    let v = interpolate(from, to, t);
                    ring.push(place(
                        v,
                        value(&format!("pins.{i}.x"), 0.0),
                        value(&format!("pins.{i}.y"), 0.0),
                    ));
                }
                i += 1;
            }
        }
        let centre = interpolate(a, c, 0.5);
        mesh(vertices, ring, centre);
        return;
    }
    if !interior(t) && interior(u) {
        // No single perspective transform exists for a concave quad.
        // Split across its interior diagonal and keep all four pins.
        vertices.extend([a, b, c, a, c, d]);
        return;
    } else if !interior(t) {
        // Crossed sides: split at the crossing instead of overdrawing
        // the space between the two lobes.
        for [p, q, r, s] in [[a, b, c, d], [b, c, d, a]] {
            let (along, other) = intersection(p, q, r, s);
            if interior(along) && interior(other) {
                let mut mid = p;
                for i in 0..2 {
                    mid.position[i] += along * (q.position[i] - p.position[i]);
                    mid.uv[i] = (p.uv[i] + r.uv[i]) * 0.5;
                }
                mid.pic = [0.5, 0.5];
                vertices.extend([p, mid, s, q, r, mid]);
                return;
            }
        }
    }
    vertices.extend([a, b, d, b, c, d]);
}

// Interpolate in source space. Homogeneous positions preserve the existing
// perspective when a point is inserted on a straight edge.
fn interpolate(a: Vertex, b: Vertex, t: f32) -> Vertex {
    let mut v = a;
    let wa = (1.0 - t) * a.position[2];
    let wb = t * b.position[2];
    v.position[2] = wa + wb;
    for i in 0..2 {
        v.position[i] = (wa * a.position[i] + wb * b.position[i]) / (wa + wb);
        v.uv[i] += t * (b.uv[i] - a.uv[i]);
        v.pic[i] += t * (b.pic[i] - a.pic[i]);
    }
    v
}

fn area(a: Vertex, b: Vertex, c: Vertex) -> f32 {
    (b.position[0] - a.position[0]) * (c.position[1] - a.position[1])
        - (b.position[1] - a.position[1]) * (c.position[0] - a.position[0])
}

fn mesh(vertices: &mut Vec<Vertex>, mut ring: Vec<Vertex>, centre: Vertex) {
    let n = ring.len();
    let winding = (0..n)
        .map(|i| area(centre, ring[i], ring[(i + 1) % n]))
        .sum::<f32>()
        .signum();
    if (0..n).all(|i| area(centre, ring[i], ring[(i + 1) % n]) * winding >= 0.0) {
        for i in 0..n {
            vertices.extend([centre, ring[i], ring[(i + 1) % n]]);
        }
        return;
    }
    // A deep inward bend can hide an edge from the centre. Triangulate
    // around that bend instead of drawing overlapping triangles across it.
    while ring.len() >= 3 {
        let n = ring.len();
        let Some(i) = (0..n).find(|&i| {
            let (a, b, c) = (ring[(i + n - 1) % n], ring[i], ring[(i + 1) % n]);
            area(a, b, c) * winding > 0.0
                && (2..n - 1).all(|j| {
                    let p = ring[(i + j) % n];
                    area(a, b, p) * winding < 0.0
                        || area(b, c, p) * winding < 0.0
                        || area(c, a, p) * winding < 0.0
                })
        }) else {
            break;
        };
        vertices.extend([ring[(i + n - 1) % n], ring[i], ring[(i + 1) % n]]);
        ring.remove(i);
    }
}

/// Fractions along AB and CD at their intersection, outside 0..1 if
/// the segments miss. Parallel lines have no unique intersection.
fn intersection(a: Vertex, b: Vertex, c: Vertex, d: Vertex) -> (f32, f32) {
    let delta =
        |p: Vertex, q: Vertex| (q.position[0] - p.position[0], q.position[1] - p.position[1]);
    let cross = |p: (f32, f32), q: (f32, f32)| p.0 * q.1 - p.1 * q.0;
    let ab = delta(a, b);
    let cd = delta(c, d);
    let ac = delta(a, c);
    let det = cross(ab, cd);
    if det.abs() < 1e-10 {
        return (0.0, 0.0);
    }
    (cross(ac, cd) / det, cross(ac, ab) / det)
}
