package io.github.eightbrows.appwatch.data.apps

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.SharedLibraryInfo
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import io.github.eightbrows.appwatch.data.record.ChangedPackages
import io.github.eightbrows.appwatch.data.record.ChangedPackagesSource
import io.github.eightbrows.appwatch.data.record.StaticLibrary
import io.github.eightbrows.appwatch.data.settings.SettingsRepository

/**
 * 前回のチェックから変化したパッケージを Android に問い合わせる（入れてすぐ消したアプリを拾う A、仕様書 5章）。
 * PackageManager.getChangedPackages（Android 8 から）を使う。番号は起動ごとに 0 から始まるので、
 * 起動回数（Settings.Global.BOOT_COUNT）と組で DataStore に覚え、起動回数が変わっていたら 0 から問い合わせる。
 * 初めて（覚えた番号がない）・起動回数が読めない時は、今の番号だけ覚えて、次のチェックから使う。
 */
class ChangedPackagesReader(
    private val context: Context,
    private val settings: SettingsRepository,
) : ChangedPackagesSource {

    private val packageManager: PackageManager = context.packageManager

    override suspend fun read(): ChangedPackagesSource.Pending {
        val bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        val saved = settings.changedPackagesState()
        return runCatching {
            when {
                // 初めて、または起動回数が読めない：番号だけ覚える（再起動を見分けられないと、途中を飛ばすことがあるため）
                saved == null || bootCount < 0 -> {
                    val next = packageManager.getChangedPackages(0)?.sequenceNumber ?: 0
                    ChangedPackagesSource.Pending(changed = null, nextSequence = next, bootCount = bootCount)
                }
                // 再起動の後：起動してからの変化を 0 から問い合わせる（起動の前の変化は分からない）
                saved.second != bootCount -> query(from = 0, sinceBoot = true, fallbackNext = 0, bootCount = bootCount)
                else -> query(from = saved.first, sinceBoot = false, fallbackNext = saved.first, bootCount = bootCount)
            }
        }.getOrElse {
            // 問い合わせに失敗しても、チェックそのものは続ける（A だけ使わない）
            ChangedPackagesSource.Pending(changed = null, nextSequence = saved?.first ?: 0, bootCount = bootCount)
        }
    }

    override suspend fun commit(pending: ChangedPackagesSource.Pending) {
        settings.setChangedPackagesState(pending.nextSequence, pending.bootCount)
    }

    private fun query(from: Int, sinceBoot: Boolean, fallbackNext: Int, bootCount: Int): ChangedPackagesSource.Pending {
        val result = packageManager.getChangedPackages(from)
        val names = result?.packageNames.orEmpty().toSet()
        val changed = ChangedPackages(
            changedNames = names,
            onDevice = names.filterTo(HashSet()) { isOnDevice(it) },
            libraries = StaticLibraries.read(packageManager),
            sinceBoot = sinceBoot,
            bootAt = System.currentTimeMillis() - SystemClock.elapsedRealtime(),
        )
        return ChangedPackagesSource.Pending(changed = changed, nextSequence = result?.sequenceNumber ?: fallbackNext, bootCount = bootCount)
    }

    /** 今も端末にあるか（普通の一覧に出ない無効のアプリ・Android の部品（APEX）も含めて確かめる）。 */
    private fun isOnDevice(packageName: String): Boolean {
        var flags = PackageManager.MATCH_DISABLED_COMPONENTS or PackageManager.MATCH_DISABLED_UNTIL_USED_COMPONENTS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) flags = flags or PackageManager.MATCH_APEX
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                packageManager.getPackageInfo(packageName, flags)
            }
        }.isSuccess
    }
}

/** 端末にある静的な共有ライブラリ（Play の更新で入れ替わる部品など）。入れてすぐ消したアプリから除くのに使う。 */
object StaticLibraries {
    fun read(packageManager: PackageManager): List<StaticLibrary> = runCatching {
        packageManager.getSharedLibraries(0)
            .filter { it.type == SharedLibraryInfo.TYPE_STATIC }
            .map { lib ->
                val version = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    lib.longVersion
                } else {
                    @Suppress("DEPRECATION")
                    lib.version.toLong()
                }
                StaticLibrary(name = lib.name, version = version)
            }
    }.getOrDefault(emptyList())
}
