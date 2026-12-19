// Run only with the Firebase Emulator Suite, never production. See docs/templates.md.
const assert = require('node:assert/strict')
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing')
const { doc, collection, setDoc, getDoc, getDocs, updateDoc, deleteDoc, query, where,
  orderBy, limit, serverTimestamp, setLogLevel } = require('firebase/firestore')

async function main() {
  const host = process.env.FIRESTORE_EMULATOR_HOST || ''
  assert.match(host, /^(127\.0\.0\.1|localhost):\d+$/)
  const env = await initializeTestEnvironment({ projectId: 'demo-hatcut' })
  setLogLevel('silent')
  try {
    const login = (id, provider = 'google.com') => env.authenticatedContext(id, {
      firebase: { sign_in_provider: provider, identities: {} }
    }).firestore()
    const alice = login('alice'), bob = login('bob'), guest = env.unauthenticatedContext().firestore()
    const id = 'abcdefghij0123456789', other = '9876543210jihgfedcba'
    const item = (db, code = id) => doc(db, 'templates', code)
    const data = {owner:'alice', v:1, created:serverTimestamp(), discoverable:false, recipe:'1080,1920,30,1,1,0,1,1,1'}
    await assertFails(setDoc(item(guest), data))
    await assertFails(setDoc(item(login('alice','password')), data))
    await assertFails(setDoc(item(bob), data))
    await assertFails(setDoc(item(alice), {...data, caption:'private'}))
    await assertFails(setDoc(item(alice), {...data, recipe:'content://media/photos/private.jpg'}))
    await assertFails(setDoc(item(alice), {...data, recipe:'1'.repeat(48001)}))
    await assertSucceeds(setDoc(item(alice), data))
    await assertSucceeds(setDoc(item(alice,other), {...data, discoverable:true}))
    await assertFails(getDoc(item(guest)))
    await assertSucceeds(getDoc(item(bob)))
    await assertFails(getDocs(query(collection(bob,'templates'),limit(12))))
    const feed = query(collection(bob,'templates'),where('discoverable','==',true),orderBy('created','desc'),limit(12))
    assert.deepEqual((await assertSucceeds(getDocs(feed))).docs.map(d=>d.id), [other])
    const mine = db => query(collection(db,'templates'),where('owner','==','alice'),limit(30))
    assert.equal((await assertSucceeds(getDocs(mine(alice)))).size,2)
    await assertFails(getDocs(mine(bob)))
    await assertFails(deleteDoc(item(bob)))
    await assertFails(updateDoc(item(alice),{owner:'bob'}))
    await assertFails(setDoc(doc(alice,'other','test'),data))
    const report = db => doc(db,'templateReports','bob_'+id)
    await assertSucceeds(setDoc(report(bob),{owner:'bob', code:id, reason:'abuse',created:serverTimestamp()}))
    await assertFails(getDoc(report(alice)))
    await assertSucceeds(getDocs(query(collection(bob,'templateReports'),where('owner','==','bob'),limit(30))))
    await assertSucceeds(deleteDoc(report(bob)))
    await assertSucceeds(deleteDoc(item(alice)))
    await env.withSecurityRulesDisabled(async ctx => setDoc(doc(ctx.firestore(),'blockedPublishers','alice'),{}))
    await assertFails(setDoc(item(alice),data))
    console.log('Template rule checks passed')
  } finally { await env.cleanup() }
}
main().catch(err => {console.error(err);process.exitCode=1})
