package io.github.eightbrows.appwatch.data.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * 【開発版だけ・ステップ34の試し】マニフェストに書いた受け取り口で、アプリの削除の知らせを受け取り、ログに出す。
 * 画面・記録（データベース）・書き出しには何も残さない。
 *
 * ACTION_PACKAGE_FULLY_REMOVED は、Android 8 以降でもマニフェストで受け取れる例外の一覧に入っている。
 * 比べるために ACTION_PACKAGE_ADDED・ACTION_PACKAGE_REMOVED・ACTION_PACKAGE_REPLACED も同じ受け取り口に書く
 * （例外に入っていないので、targetSdk 26 以上では届かないはず）。
 * ログは「adb logcat -s AWProbe」で見る。
 */
class DebugPackageRemovedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pkg = intent.data?.schemeSpecificPart
        val uid = intent.getIntExtra(Intent.EXTRA_UID, -1)
        val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
        val dataRemoved = intent.getBooleanExtra(Intent.EXTRA_DATA_REMOVED, false)
        Log.i(
            "AWProbe",
            "B: received action=${intent.action} pkg=$pkg uid=$uid replacing=$replacing dataRemoved=$dataRemoved " +
                "at=${System.currentTimeMillis()}",
        )
    }
}
