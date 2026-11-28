package io.github.eightbrows.appwatch.data.apps

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.edit

/**
 * 【開発版だけ・ステップ34の試し】チェックの時に PackageManager.getChangedPackages を呼び、結果をログに出す。
 * 画面・記録（データベース）・書き出しには何も残さない。正式版では空の同じ名前の部品（src/release）になる。
 *
 * 前回の sequenceNumber と、そのときの起動回数（Settings.Global.BOOT_COUNT）は、開発版だけの SharedPreferences に保存する。
 * ログは「adb logcat -s AWProbe」で見る。
 */
object ChangedPackagesProbe {

    private const val TAG = "AWProbe"
    private const val PREFS = "debug_step34_changed_packages"

    fun afterCheck(context: Context) {
        runCatching { probe(context) }.onFailure { Log.w(TAG, "A: failed", it) }
    }

    private fun probe(context: Context) {
        val pm = context.packageManager
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val bootNow = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        val savedBoot = prefs.getInt("boot", -1)
        val savedSeq = prefs.getInt("seq", -1)
        Log.i(TAG, "A: check boot=$bootNow savedBoot=$savedBoot savedSeq=$savedSeq")

        // 1) 前回の番号から（まだなければ 0 から）
        val asked = savedSeq.coerceAtLeast(0)
        val fromSaved = pm.getChangedPackages(asked)
        log(pm, "since saved seq=$asked", fromSaved?.sequenceNumber, fromSaved?.packageNames)

        // 2) 比べるために、起動してからの全部（0 から）。再起動の後にどこまでさかのぼれるかを見る
        val fromZero = pm.getChangedPackages(0)
        log(pm, "since 0", fromZero?.sequenceNumber, fromZero?.packageNames)

        // 次に使う番号：起動回数が変わっていたら（再起動）、番号は 0 からやり直しなので 0 からの結果の番号を使う
        val rebooted = savedBoot >= 0 && savedBoot != bootNow
        val next = when {
            rebooted -> fromZero?.sequenceNumber ?: 0
            fromSaved != null -> fromSaved.sequenceNumber
            savedSeq < 0 -> fromZero?.sequenceNumber ?: 0
            else -> savedSeq
        }
        if (rebooted) Log.i(TAG, "A: reboot detected (boot $savedBoot -> $bootNow), restart from seq=$next")
        prefs.edit { putInt("seq", next).putInt("boot", bootNow) }
    }

    private fun log(pm: PackageManager, label: String, seq: Int?, names: List<String>?) {
        if (names == null) {
            Log.i(TAG, "A: $label -> null (no changes)")
            return
        }
        // 今も端末にあるか（ないものが「チェックの間に入れて消した」かもしれないアプリ）
        val absent = names.filter { name -> runCatching { pm.getPackageInfo(name, 0) }.isFailure }
        Log.i(TAG, "A: $label -> seq=$seq count=${names.size} names=${names.sorted()}")
        Log.i(TAG, "A: $label -> not on device now=${absent.sorted()}")
    }
}
