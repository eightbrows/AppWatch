package io.github.eightbrows.appwatch.data.record

import io.github.eightbrows.appwatch.model.AppKind
import io.github.eightbrows.appwatch.model.InstallSource

// 「入れてすぐ消した」アプリ（チェックとチェックの間に入って消えたアプリ）の決まり（仕様書 5章）。
// Android と Room を使わない純粋な関数だけを置く。
//
// 拾い方は2つ。
// - A：チェックの時に、前回のチェックから変化したパッケージの名前を Android に問い合わせる（getChangedPackages）。
//   問い合わせの番号は起動ごとに 0 から始まるので、起動回数も一緒に覚え、変わっていたら 0 から問い合わせる。
// - B：アプリが完全に削除された時の知らせ（ACTION_PACKAGE_FULLY_REMOVED）を受け取る。
// A と B で同じアプリを拾ったら1つにまとめる（時刻の分かる B を残す）。

/** 端末にある静的な共有ライブラリ（Play の更新で入れ替わる部品など）。名前と版。 */
data class StaticLibrary(val name: String, val version: Long)

/**
 * A の問い合わせの結果（チェックの直前に読む）。
 * @param changedNames 前回の問い合わせから変化したパッケージの名前（変化がなければ空）
 * @param onDevice [changedNames] のうち、今も端末にあるもの（普通の一覧に出ないパッケージも含めて確かめたもの）
 * @param libraries 端末にある静的な共有ライブラリ
 * @param sinceBoot 起動回数が変わっていた（再起動の後）ので、起動してからの変化を問い合わせたか
 * @param bootAt 起動した時刻（[sinceBoot] の時の幅の始まりに使う）
 */
data class ChangedPackages(
    val changedNames: Set<String>,
    val onDevice: Set<String>,
    val libraries: List<StaticLibrary>,
    val sinceBoot: Boolean,
    val bootAt: Long,
)

object QuickRemovalRules {

    /**
     * 静的な共有ライブラリのパッケージか。端末の中では「ライブラリの名前_版」の名前のパッケージになり、
     * 普通のアプリの一覧には出ない。今あるライブラリと同じ名前で、後ろが「_数字」なら、入れ替わった古い版もライブラリとみなす。
     */
    fun isLibraryPackage(packageName: String, libraries: List<StaticLibrary>): Boolean =
        libraries.any { lib ->
            packageName == "${lib.name}_${lib.version}" ||
                (packageName.startsWith(lib.name + "_") && packageName.substring(lib.name.length + 1).let { suffix ->
                    suffix.isNotEmpty() && suffix.all(Char::isDigit)
                })
        }

    /**
     * A：問い合わせで返ったパッケージのうち、「入れてすぐ消した」とするもの。
     * - 今は端末にない（[ChangedPackages.onDevice] にも、今回の一覧 [scannedNow] にもない）
     * - 前回の記録で端末にあったものではない（端末にあったものは、今回の見比べで「削除」になる）
     * - 本アプリ・静的な共有ライブラリではない
     * - 同じ幅の中で、すでに B で拾っていない（拾っていれば、時刻の分かる B の記録を残す）
     * @param windowFrom 幅の始まり（前回のチェック、再起動の後なら起動した時刻）
     */
    fun candidatesFromChanged(
        changed: ChangedPackages,
        scannedNow: Set<String>,
        previous: Map<String, TrackedApp>,
        selfPackageName: String,
        windowFrom: Long,
        ignored: Set<String> = emptySet(),
    ): List<String> = changed.changedNames
        .filter { name ->
            val before = previous[name]
            name !in changed.onDevice &&
                name !in scannedNow &&
                name != selfPackageName &&
                name !in ignored &&
                !isLibraryPackage(name, changed.libraries) &&
                before?.isPresent != true &&
                !(before != null && before.quickRemoved && (before.removedAt ?: Long.MIN_VALUE) >= windowFrom)
        }
        .sorted()

    /**
     * A の幅の始まり：前回のチェックの時刻。再起動の後は、起動した時刻（起動の前の変化は問い合わせられない）。
     * 起動した時刻が前回のチェックより前なら（起動回数の読み違いなど）、前回のチェックにする。
     */
    fun windowFrom(lastCheckAt: Long, changed: ChangedPackages): Long =
        if (changed.sinceBoot) maxOf(changed.bootAt, lastCheckAt) else lastCheckAt

    /**
     * B：削除の知らせを「入れてすぐ消した」として記録するか。
     * 前回の記録で端末にあったアプリは、次のチェックで「削除」として残るので、ここでは記録しない。
     */
    fun shouldRecordRemoval(
        packageName: String,
        previous: TrackedApp?,
        selfPackageName: String,
        libraries: List<StaticLibrary>,
        ignored: Set<String> = emptySet(),
    ): Boolean = packageName.isNotBlank() &&
        packageName != selfPackageName &&
        packageName !in ignored &&
        !isLibraryPackage(packageName, libraries) &&
        previous?.isPresent != true

    /**
     * 記録の行（app_current）。前に記録のあるアプリ（以前に削除したもの）は、分かっている名前・版などを残し、
     * 消えた時刻と印だけ変える。初めてのアプリは、名前の代わりにパッケージ名で、版・署名・入手元などは分からない形にする。
     * @param removedFrom 時刻が幅の時の始まり（B なら null）
     */
    fun quickRemovedRow(
        packageName: String,
        before: TrackedApp?,
        removedAt: Long,
        removedFrom: Long?,
        now: Long,
    ): TrackedApp = before?.copy(
        isPresent = false,
        removedAt = removedAt,
        removedFrom = removedFrom,
        quickRemoved = true,
        updatedAt = now,
    ) ?: TrackedApp(
        packageName = packageName,
        name = packageName,
        versionName = null,
        versionCode = 0,
        kind = AppKind.USER_INSTALLED,
        source = InstallSource.UNKNOWN,
        installerPackage = null,
        initiatingPackage = null,
        isEnabled = true,
        staticWarnings = emptySet(),
        signerSha256 = emptyList(),
        firstInstallTime = 0,
        lastUpdateTime = 0,
        isPresent = false,
        firstSeenAt = removedAt,
        addedAt = removedFrom ?: removedAt,
        removedAt = removedAt,
        reinstalledAt = null,
        signatureChangedAt = null,
        updatedAt = now,
        quickRemoved = true,
        removedFrom = removedFrom,
    )

    /** 変化（app_event）。名前は記録の行と同じ（初めてのアプリはパッケージ名）。 */
    fun quickRemovedChange(row: TrackedApp, removedAt: Long, removedFrom: Long?): AppChange = AppChange(
        type = ChangeType.QUICK_REMOVED,
        packageName = row.packageName,
        name = row.name,
        occurredAt = removedAt,
        occurredFrom = removedFrom,
    )

    /**
     * 拾わないパッケージ。開発版では、本アプリの端末上のテストで入れて消すテスト用パッケージ（本アプリの名前 + ".test"）を除く。
     * 正式版では何も除かない。
     */
    fun ignoredPackages(selfPackageName: String, isDebug: Boolean): Set<String> =
        if (isDebug) setOf("$selfPackageName.test") else emptySet()

    /** チェックで一度も見ていない（版・署名・入手元などが分からない）行か。 */
    fun isUnknownApp(app: TrackedApp): Boolean = app.quickRemoved && app.firstInstallTime == 0L && app.signerSha256.isEmpty()
}
