package io.github.eightbrows.appwatch.data.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.eightbrows.appwatch.AppWatchApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * アプリが完全に削除された知らせ（ACTION_PACKAGE_FULLY_REMOVED）を受け取る（入れてすぐ消したアプリを拾う B、仕様書 5章）。
 * この知らせは、Android 8 以降でもマニフェストで受け取れる例外に入っている。入れ直し（更新）では届かない。
 * 前回の記録で端末になかったアプリなら、パッケージ名と時刻を「入れてすぐ消した」として記録する（判断は RecordRepository）。
 * 受け取り口の時間内に終えるよう、goAsync で短く記録して終わる。本アプリが強制停止されている間は届かない（A で拾う）。
 */
class PackageRemovedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_FULLY_REMOVED) return
        val packageName = intent.data?.schemeSpecificPart ?: return
        val at = System.currentTimeMillis()
        val app = context.applicationContext as AppWatchApplication
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val libraries = StaticLibraries.read(context.packageManager)
                app.recordRepository.recordQuickRemoval(packageName, at, libraries)
            } catch (e: Exception) {
                // 記録できなくても、知らせの受け取りは終える（次のチェックの A で拾えることがある）
            } finally {
                pending.finish()
            }
        }
    }
}
