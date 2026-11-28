package io.github.eightbrows.appwatch.data.apps

import android.content.Context

/** 正式版では何もしない（ステップ34の試しは開発版だけ。src/debug の同じ名前の部品を見る）。 */
object ChangedPackagesProbe {
    @Suppress("UNUSED_PARAMETER")
    fun afterCheck(context: Context) = Unit
}
