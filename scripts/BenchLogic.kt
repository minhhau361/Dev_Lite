import java.io.File

fun runPass(tokens: Array<String>): Int {
    val total = tokens.size
    var low = 0
    var high = 0
    var maxLow = 0
    var maxHigh = 0
    var dragonRuns = 0
    var runToken: String? = null
    var runLen = 0

    for (t in tokens) {
        if (t == "L") low++ else high++
        if (t == runToken) {
            runLen++
        } else {
            if (runLen >= 4) dragonRuns++
            runToken = t
            runLen = 1
        }
        if (t == "L" && runLen > maxLow) maxLow = runLen
        if (t == "H" && runLen > maxHigh) maxHigh = runLen
    }
    if (runLen >= 4) dragonRuns++

    var pct = (low * 100) / total
    if (pct == 50) pct = 53
    return pct + maxLow + maxHigh + dragonRuns + high
}

fun main(args: Array<String>) {
    val iterations = 20000
    val seqLen = 500
    val history = Array(seqLen) { i -> if ((i * 7 + (i shr 2)) % 3 == 0) "H" else "L" }

    var sink = 0
    repeat(1500) { sink += runPass(history) }

    val startNs = System.nanoTime()
    repeat(iterations) { sink += runPass(history) }
    val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
    val usPerOp = (elapsedMs * 1000.0) / iterations
    val opsPerSec = Math.round((iterations / elapsedMs) * 1000.0)

    val json = """
        {
          "engine": "kotlin-jvm",
          "iterations": $iterations,
          "sequence_length": $seqLen,
          "elapsed_ms": ${"%.2f".format(java.util.Locale.US, elapsedMs)},
          "us_per_op": ${"%.3f".format(java.util.Locale.US, usPerOp)},
          "ops_per_sec": $opsPerSec,
          "checksum": $sink
        }
    """.trimIndent()

    val outPath = if (args.isNotEmpty()) args[0] else "bench-logic-jvm.json"
    File(outPath).writeText(json)
    println(json)
}
