// SPDX-License-Identifier: GPL-3.0-or-later
package org.meshtastic.kzstd.internal

import org.meshtastic.kzstd.ZstdException

/** [require] for frame data: throws the codec's one public error type, [ZstdException]. */
internal inline fun zstdCheck(value: Boolean, lazyMessage: () -> String) {
    if (!value) throw ZstdException(lazyMessage())
}
