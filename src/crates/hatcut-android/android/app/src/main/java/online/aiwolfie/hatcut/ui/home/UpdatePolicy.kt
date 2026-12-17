package online.aiwolfie.hatcut.ui.home

/** A new release bypasses the reminder delay for a previous version. */
internal fun shouldOfferUpdate(
    version: Int,
    lastVersion: Int,
    lastOfferedAt: Long,
    now: Long,
    manual: Boolean,
): Boolean = manual || version != lastVersion || now < lastOfferedAt ||
    now - lastOfferedAt >= 24 * 60 * 60 * 1000L
