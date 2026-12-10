package io.demonad.monolith.analytics

/**
 * The one result shape every Phase B engine returns: either a value with how far to trust it, or an
 * explicit abstention with a machine-readable reason. Never a fabricated number standing in for "not
 * enough evidence".
 *
 * Both arms carry the same [method] id and [evidence] rows, so a FormulaTrace drawer can show why a
 * number is what it is, or why there is no number, from the envelope alone. Pure Kotlin: no Android,
 * no Room, no clock.
 */
sealed interface MetricEnvelope<out T> {
    /** Stable engine id plus version, e.g. `personal-banister-load/v1`. Lower-case, no spaces. */
    val method: String

    /** The intermediate quantities the engine used, in display order. */
    val evidence: List<Evidence>

    data class Value<out T>(
        val value: T,
        override val method: String,
        val status: Status = Status.TRUSTED,
        /** Optional 0..1 confidence for engines that have one (the causal stager caps wrist PRV at 0.60). */
        val confidence: Double? = null,
        override val evidence: List<Evidence> = emptyList(),
    ) : MetricEnvelope<T> {
        init {
            requireMethod(method)
            require(confidence == null || (confidence.isFinite() && confidence in 0.0..1.0)) {
                "confidence must be null or within 0..1, was $confidence"
            }
        }
    }

    data class Abstain(
        val reason: AbstainReason,
        override val method: String,
        override val evidence: List<Evidence> = emptyList(),
    ) : MetricEnvelope<Nothing> {
        init {
            requireMethod(method)
        }
    }

    enum class Status {
        /** Baseline or coverage meets the engine's full bar. */
        TRUSTED,

        /** Enough to compute, not enough to trust fully (for example 3 to 6 baseline days). */
        CALIBRATING,
    }

    companion object {
        private val METHOD = Regex("[a-z0-9][a-z0-9._-]*(/v[0-9]+)?")

        internal fun requireMethod(method: String) {
            require(METHOD.matches(method)) { "method must match ${METHOD.pattern}, was '$method'" }
        }

        /**
         * Gate a computation on baseline depth. Below [need] the engine abstains with `need_baseline`
         * and [compute] is never called, so no fallback baseline can be fabricated. From [need] up to
         * [trustedAt] - 1 the value is CALIBRATING; at [trustedAt] or more it is TRUSTED.
         */
        fun <T> gateOnBaseline(
            method: String,
            have: Int,
            need: Int,
            trustedAt: Int,
            evidence: List<Evidence> = emptyList(),
            compute: () -> T,
        ): MetricEnvelope<T> {
            require(need >= 0 && trustedAt >= need) { "need=$need, trustedAt=$trustedAt" }
            if (have < need) return Abstain(AbstainReason.needBaseline(have, need), method, evidence)
            val status = if (have >= trustedAt) Status.TRUSTED else Status.CALIBRATING
            return Value(compute(), method, status, evidence = evidence)
        }
    }
}

/**
 * Why an engine refused to produce a value. [wire] is the stable text form used in trace lines and
 * strap logs: `code` alone, or `code:k=v,k=v` with parameters in the order given.
 */
data class AbstainReason(val code: String, val params: List<Pair<String, String>> = emptyList()) {
    init {
        require(CODE.matches(code)) { "code must match ${CODE.pattern}, was '$code'" }
        params.forEach { (k, v) ->
            require(CODE.matches(k)) { "param key must match ${CODE.pattern}, was '$k'" }
            require(v.isNotEmpty() && v.none { it == ',' || it == '=' || it == ':' || it.isWhitespace() }) {
                "param value must be non-empty with no ',', '=', ':' or whitespace, was '$v'"
            }
        }
    }

    val wire: String
        get() = if (params.isEmpty()) code else code + ":" + params.joinToString(",") { "${it.first}=${it.second}" }

    override fun toString(): String = wire

    companion object {
        private val CODE = Regex("[a-z][a-z0-9_]*")

        /** Parses [wire]; null when it is not a well-formed reason. */
        fun parse(wire: String): AbstainReason? {
            val colon = wire.indexOf(':')
            val code = if (colon < 0) wire else wire.substring(0, colon)
            if (colon < 0) return runCatching { AbstainReason(code) }.getOrNull()
            val params = wire.substring(colon + 1).split(',').map { part ->
                val eq = part.indexOf('=')
                if (eq <= 0) return null
                part.substring(0, eq) to part.substring(eq + 1)
            }
            return runCatching { AbstainReason(code, params) }.getOrNull()
        }

        fun needBaseline(have: Int, need: Int) =
            AbstainReason("need_baseline", listOf("have" to have.toString(), "need" to need.toString()))

        val JITTER_REJECTED = AbstainReason("jitter_rejected")
        val OFF_WRIST = AbstainReason("off_wrist")
        val STALE_STREAM = AbstainReason("stale_stream")
        val MISSING_HR_OR_ACCEL = AbstainReason("missing_hr_or_accel")
        val THIN_COVERAGE = AbstainReason("thin_coverage")
        val WARMUP = AbstainReason("warmup")
    }
}

/** One named intermediate quantity. [value] is null when the engine could not compute it. */
data class Evidence(val name: String, val value: Double?, val unit: String = "", val note: String = "") {
    init {
        require(name.isNotBlank()) { "evidence name must not be blank" }
    }
}

fun <T> MetricEnvelope<T>.valueOrNull(): T? = (this as? MetricEnvelope.Value<T>)?.value

fun <T, R> MetricEnvelope<T>.map(transform: (T) -> R): MetricEnvelope<R> = when (this) {
    is MetricEnvelope.Value -> MetricEnvelope.Value(transform(value), method, status, confidence, evidence)
    is MetricEnvelope.Abstain -> this
}

/**
 * The envelope as trace lines: one header line, then one line per evidence row. Stable text so a
 * drawer and a strap log can show the same thing.
 */
fun MetricEnvelope<*>.traceLines(): List<String> {
    val head = when (this) {
        is MetricEnvelope.Value -> buildString {
            append("$method value=$value status=${status.name.lowercase()}")
            confidence?.let { append(" confidence=$it") }
        }
        is MetricEnvelope.Abstain -> "$method abstain=${reason.wire}"
    }
    return listOf(head) + evidence.map { e ->
        buildString {
            append("$method evidence ${e.name}=${e.value ?: "n/a"}")
            if (e.unit.isNotEmpty()) append(" ${e.unit}")
            if (e.note.isNotEmpty()) append(" (${e.note})")
        }
    }
}
