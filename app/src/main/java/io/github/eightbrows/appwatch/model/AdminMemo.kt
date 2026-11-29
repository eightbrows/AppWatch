package io.github.eightbrows.appwatch.model

/** 一覧に出す管理者メモの決まり（仕様書 6章）。 */
object AdminMemo {

    /**
     * 一覧に1行で出すメモの文。前後の空白と、先頭の空の行を除いた最初の行。
     * メモがない・空・空白だけなら null（一覧には何も出さない）。
     */
    fun firstLine(memo: String?): String? =
        memo?.trim()?.takeIf { it.isNotEmpty() }?.lineSequence()?.first()?.trim()
}
