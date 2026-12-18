import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

object IconPolicy {
    const val catalog = "src/main/java/com/majyd/casa/ui/icons/DomesticIcons.kt"
    const val renderer = "src/main/java/com/majyd/casa/ui/icons/DomesticIcon.kt"
    val name = Regex("ic_ph_[a-z0-9]+(?:_[a-z0-9]+)*_(regular|duotone)")
    val directional = setOf("ic_ph_arrow_left_regular", "ic_ph_caret_left_regular", "ic_ph_caret_right_regular")

    // Keep offsets and newlines intact. Kotlin string templates contain executable code.
    fun code(source: String, kotlin: Boolean = true): String {
        val out = CharArray(source.length) { if (source[it] == '\n') '\n' else ' ' }
        var i = 0
        fun at(token: String) = source.startsWith(token, i)
        fun scan(template: Boolean) {
            var braces = 0
            while (i < source.length) {
                when {
                    at("//") -> i = source.indexOf('\n', i).let { if (it < 0) source.length else it }
                    at("/*") -> {
                        i += 2
                        var depth = 1
                        while (depth > 0 && i < source.length) {
                            when {
                                kotlin && at("/*") -> { depth++; i += 2 }
                                at("*/") -> { depth--; i += 2 }
                                else -> i++
                            }
                        }
                    }
                    at("\"") || at("'") -> {
                        val quote = if (at("\"\"\"")) "\"\"\"" else source[i].toString()
                        i += quote.length
                        while (i < source.length && !at(quote)) {
                            when {
                                quote.length == 1 && at("\\") -> i += 2
                                kotlin && quote != "'" && at("\${") -> { i += 2; scan(true) }
                                else -> i++
                            }
                        }
                        i += quote.length
                    }
                    template && at("}") && braces == 0 -> { i++; return }
                    else -> {
                        if (at("{")) braces++
                        if (at("}")) braces--
                        if (source[i] != '\u0060') out[i] = source[i]
                        i++
                    }
                }
            }
        }
        scan(false)
        return String(out)
    }

    private val material = Regex("""\bandroidx\s*\.\s*compose\s*\.\s*material\s*\.\s*icons\b|\bIcons\s*\.\s*(?:Default|Filled|Outlined|Rounded|Sharp|TwoTone|AutoMirrored)\b""")
    private val raw = Regex("""\bIcon\s*\(|\bimport\s+androidx\s*\.\s*compose\s*\.\s*material3?\s*\.\s*Icon\b|::\s*Icon\b""")
    private val resource = Regex("""\bic_ph_\w+""")

    fun violations(path: String, source: String): List<String> {
        val body = code(source, path.endsWith(".kt"))
        val errors = mutableListOf<String>()
        fun reject(pattern: Regex, reason: String) {
            pattern.findAll(body).forEach {
                val line = body.substring(0, it.range.first).count { c -> c == '\n' } + 1
                errors += "$path:$line: ${it.value.trim()} — $reason; usa DomesticIcon y DomesticIcons"
            }
        }
        reject(material, "Material Icons prohibido")
        if (path != renderer) reject(raw, "Icon fuera del renderizador")
        if (path != catalog) reject(resource, "recurso fuera del catálogo")
        return errors
    }

    fun forbidden(group: String?, module: String) =
        group == "androidx.compose.material" && module.startsWith("material-icons-")

    fun associations(source: String, resources: Set<String>): List<String> {
        val body = code(source).substringAfter("enum class DomesticIcons").substringAfter("{")
        val entry = Regex("""\b(\w+)\s*\(\s*R\s*\.\s*drawable\s*\.\s*(ic_ph_\w+)\s*\)""")
        val entries = entry.findAll(body).toList()
        val used = entries.map { it.groupValues[2] }.toSet()
        val errors = mutableListOf<String>()
        if (entries.isEmpty() || body.replace(entry, "")
                .any { !it.isWhitespace() && it !in ",;}" }) {
            errors += "$catalog: se espera Nombre(R.drawable.ic_ph_nombre_variante) por entrada"
        }
        entries.forEach {
            val (id, icon) = it.destructured
            if (icon !in resources) errors += "$catalog: $id apunta a $icon inexistente; añade su vector"
        }
        (resources - used).forEach { errors += "$it huérfano: regístralo en DomesticIcons" }
        return errors
    }

    fun vector(file: File, factory: DocumentBuilderFactory) {
        val id = file.nameWithoutExtension
        require(file.extension == "xml" && name.matches(id)) { "nombre o variante incorrectos" }
        val root = factory.newDocumentBuilder().parse(file).documentElement
        fun Element.android(attr: String) = getAttributeNS("http://schemas.android.com/apk/res/android", attr)
        require(root.tagName == "vector" && listOf("viewportWidth", "viewportHeight").all {
            (root.android(it).toFloatOrNull() ?: 0f) > 0f
        }) { "se requiere un VectorDrawable con viewport positivo" }
        if (id in directional) require(root.android("autoMirrored") == "true") { "falta autoMirrored para RTL" }
        val paths = root.getElementsByTagName("path")
        require(paths.length > 0) { "vector sin trazados" }
        val alphas = (0 until paths.length).map {
            val path = paths.item(it) as Element
            require(path.android("pathData").trim().firstOrNull()?.uppercaseChar() == 'M') { "pathData inválido" }
            path.android("fillAlpha").ifEmpty { "1" }.toFloat().also { a -> require(a in 0f..1f) }
        }
        if (id.endsWith("_duotone")) require(alphas.any { it > 0 && it < 1 } && 1f in alphas) {
            "Duotone requiere capas translúcida y opaca"
        }
    }
}

tasks.register("testIconographyPolicy") {
    group = "verification"
    doLast {
        val samples = mapOf(
            "DomesticIcon(DomesticIcons.Back, null)" to true,
            "/* Icon(x) /* Icons.Default.Home */ */ // ic_ph_test" to true,
            "val url = \"https://example/Icons.Filled.Home/*\" " to true,
            "val text = \"\"\"Icon(x) // ic_ph_test\"\"\"" to true,
            "val url = \"https://example\"; Icon(x)" to false,
            "val text = \"/*\"; Icons.Default.Home" to false,
            "val value = \"\${Icons.Filled.Add}\"" to false,
            "import androidx.compose.material.icons.filled.*" to false,
            "import androidx.compose.material.icons.filled.Home" to false,
            "import androidx.compose.material3.IconButton" to true,
            "Icons.AutoMirrored.Filled.ArrowBack" to false,
            "import androidx.compose.material.icons.Icons as Legacy" to false,
            "androidx.compose.material.icons.Icons.Filled.Home" to false,
            "import androidx.compose.material3.Icon as Draw" to false,
            "androidx.compose.material3.Icon(x, null)" to false,
            "R.drawable.ic_ph_house_duotone" to false,
            "Icon(x, null)" to false,
        )
        samples.forEach { (sample, valid) ->
            check(IconPolicy.violations("src/release/Test.kt", sample).isEmpty() == valid) { sample }
            logger.lifecycle("OK: $sample")
        }
        listOf("Default", "Filled", "Outlined", "Rounded", "Sharp", "TwoTone", "AutoMirrored").forEach {
            check(IconPolicy.violations("Test.kt", "Icons . $it . Home").isNotEmpty())
        }
        check(IconPolicy.violations(IconPolicy.renderer, "Icon(painter, null)").isEmpty())
        val catalog = "enum class DomesticIcons { A(R.drawable.ic_ph_x_regular), B(R.drawable.ic_ph_x_regular) }"
        check(IconPolicy.violations(IconPolicy.catalog, catalog).isEmpty())
        check(IconPolicy.associations(catalog, setOf("ic_ph_x_regular")).isEmpty())
        check(IconPolicy.associations(catalog, emptySet()).any { "inexistente" in it })
        check(IconPolicy.associations(catalog, setOf("ic_ph_x_regular", "ic_ph_y_regular")).any { "huérfano" in it })
        check(IconPolicy.forbidden("androidx.compose.material", "material-icons-extended"))
        check(!IconPolicy.forbidden("androidx.compose.material3", "material3"))
    }
}

val iconSources = fileTree("src") { include("**/*.kt", "**/*.java") }
val iconFiles = fileTree("src") { include("**/res/**/ic_ph_*") }
val resourceXml = fileTree("src") { include("**/res/**/*.xml", "**/AndroidManifest.xml") }
val licenseFile = file("src/main/assets/licenses/phosphor-icons-LICENSE.txt")
val verifyIcons = tasks.register("verifyIconography") {
    group = "verification"
    dependsOn("testIconographyPolicy")
    inputs.files(iconSources, iconFiles, resourceXml, licenseFile)
    doLast {
        val errors = mutableListOf<String>()
        iconSources.forEach {
            errors += IconPolicy.violations(it.relativeTo(projectDir).invariantSeparatorsPath, it.readText())
        }
        configurations.forEach { config ->
            config.dependencies.forEach { dep ->
                if (IconPolicy.forbidden(dep.group, dep.name)) {
                    errors += "$path:${config.name}: $dep prohibida; usa DomesticIcons sin Material Icons"
                }
            }
        }
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val directResource = Regex("""@(?:[\w.]+:)?drawable/ic_ph_\w+""")
        resourceXml.forEach { xml ->
            val source = xml.readText().replace(Regex("(?s)<!--.*?-->")) {
                "\n".repeat(it.value.count { c -> c == '\n' })
            }
            source.lineSequence().forEachIndexed { index, line ->
                directResource.find(line)?.let {
                    errors += "$xml:${index + 1}: ${it.value} fuera del catálogo; usa DomesticIcons"
                }
            }
        }
        iconFiles.forEach { file ->
            runCatching {
                require(file.parentFile.name.startsWith("drawable")) { "debe estar en drawable" }
                IconPolicy.vector(file, factory)
            }.onFailure { errors += "$file: ${it.message}" }
        }
        val main = iconFiles.filter { it.parentFile == file("src/main/res/drawable") }
        val resources = main.map { it.nameWithoutExtension }.toSet()
        errors += IconPolicy.associations(file(IconPolicy.catalog).readText(), resources)
        iconFiles.filter { it.nameWithoutExtension !in resources }.forEach { errors += "$it: falta vector base" }
        val license = licenseFile.readText()
        if (!listOf("MIT License", "2023 Phosphor Icons", "Permission is hereby granted", "THE SOFTWARE IS PROVIDED").all { it in license }) {
            errors += "$licenseFile: restaura la licencia MIT original de Phosphor"
        }
        check(errors.isEmpty()) { errors.joinToString("\n") }
    }
}
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(verifyIcons) }
