// Remove entries as each screen migrates. Never generate allowances from the current tree.
val baseline = file("iconography-baseline.txt")
val production = file("src/main")
val sources = fileTree(production) { include("**/*.kt", "**/*.java") }

tasks.register("verifyIconography") {
    group = "verification"
    inputs.file(baseline)
    inputs.files(sources)
    doLast {
        val references = Regex("""\b(?:androidx\.compose\.material\.icons\.[\w.*]+|Icons\.[\w.]+|Icon\s*\()""")
        val alias = Regex("""\bimport\s+androidx\.compose\.material(?:3)?\.(?:icons\.[\w.]+|Icon)\s+as\s+\w+""")
        val catalogue = "java/com/majyd/casa/ui/icons/"
        val counts = mutableMapOf<String, Int>()
        sources.forEach { source ->
            val path = source.relativeTo(production).invariantSeparatorsPath
            val code = source.readText().replace(Regex("""(?s)/\*.*?\*/|//[^\n]*"""), " ")
                .replace("\u0060", "").replace(Regex("""\s*\.\s*"""), ".")
            check(!alias.containsMatchIn(code)) { "Alias Material no autorizado: $path" }
            if (path != catalogue + "DomesticIcons.kt") {
                check(!Regex("""\b(?:drawable\.)?ic_ph_\w+""").containsMatchIn(code)) { "Usa DomesticIcons en $path" }
            }
            references.findAll(code).forEach { match ->
                val symbol = match.value.filterNot(Char::isWhitespace)
                if (path != catalogue + "DomesticIcon.kt" || symbol != "Icon(") {
                    check(!path.contains("/ui/home/")) { "Icono ajeno al catálogo en Inicio: $symbol" }
                    val key = "$path $symbol"
                    counts[key] = counts.getOrDefault(key, 0) + 1
                }
            }
        }
        val actual = counts.map { (key, count) -> "$key $count" }.toSet()
        val expected = baseline.readLines().filter(String::isNotBlank).toSet()
        check(actual == expected) {
            "Referencias no autorizadas o modificadas: " + (actual - expected) +
                "\nExcepciones obsoletas: " + (expected - actual)
        }
    }
}
