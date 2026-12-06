package com.edge.protocol

data class ParsedFrame(
    val ok: Boolean,
    val crcOk: Boolean?,
    val typeName: String,
    val parsed: Map<String, Any?>,
) {
    companion object {
        fun invalid(): ParsedFrame =
            ParsedFrame(ok = false, crcOk = null, typeName = "INVALID/FRAGMENT", parsed = emptyMap())
    }
}
