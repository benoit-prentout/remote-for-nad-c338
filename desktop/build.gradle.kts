import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import javax.xml.parsers.DocumentBuilderFactory

plugins { id("org.jetbrains.kotlin.jvm"); id("org.jetbrains.kotlin.plugin.compose"); id("org.jetbrains.compose") }

val appVersion = providers.gradleProperty("appVersion")

/** The Android texts, as Kotlin: `R.string.x` is a number here too, so that the shared screens are the same source files. */
abstract class GenerateStrings : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val english: RegularFileProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val french: RegularFileProperty
    @get:Input abstract val version: Property<String>
    @get:OutputDirectory abstract val out: DirectoryProperty

    private fun read(f: File): Map<String, String> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).getElementsByTagName("string")
        return (0 until nodes.length).associate { nodes.item(it).attributes.getNamedItem("name").nodeValue to nodes.item(it).textContent.replace("\\n", "\n").replace(Regex("""\\(['"@?\\])"""), "$1") }
    }

    private fun literal(s: String) = "\"" + s.map { if (it in "\"\\$" || it < ' ') "\\u%04x".format(it.code) else "$it" }.joinToString("") + "\""

    @TaskAction fun write() {
        val en = read(english.get().asFile); val fr = read(french.get().asFile)
        val names = en.keys.toList()
        check(names.containsAll(fr.keys)) { "French texts without an English one: ${fr.keys - en.keys}" }
        val dir = out.get().asFile.apply { deleteRecursively(); mkdirs() }
        File(dir, "Strings.kt").writeText(buildString {
            appendLine("// Generated from app/src/main/res/values*/strings.xml")
            appendLine("package io.github.benoit_prentout.nadremote\n\nconst val APP_VERSION = ${literal(version.get())}\nconst val TEXT_COUNT = ${names.size}\n")
            appendLine("object R {\n    object string {")
            names.forEachIndexed { i, n -> appendLine("        const val $n = $i") }
            appendLine("    }\n}\n")
            for ((lang, texts) in listOf("EN" to en, "FR" to fr)) appendLine("internal val TEXTS_$lang = arrayOf(\n${names.joinToString("") { "    ${literal(texts[it] ?: en.getValue(it))},\n" }})")
        })
    }
}
val generateStrings = tasks.register<GenerateStrings>("generateStrings") {
    english = rootProject.file("app/src/main/res/values/strings.xml")
    french = rootProject.file("app/src/main/res/values-fr/strings.xml")
    version = appVersion
    out = layout.buildDirectory.dir("generated/strings")
}

kotlin {
    jvmToolchain(17)
    sourceSets["main"].kotlin.srcDir("../ui/src") // the screens and the connection logic, shared with the Android app
    sourceSets["main"].kotlin.srcDir(generateStrings)
}
tasks.processResources { from(rootProject.file("LICENSE")) } // travels with the app
dependencies {
    implementation(project(":protocol"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.9.0")
    testImplementation(kotlin("test-junit"))
    testImplementation("org.jetbrains.compose.ui:ui-test-junit4:1.13.0")
}
compose.desktop {
    application {
        mainClass = "io.github.benoit_prentout.nadremote.MainKt"
        jvmArgs("-Djava.net.preferIPv4Stack=true", "-Xmx256m")
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "Remote for NAD C 338"
            packageVersion = appVersion.get()
            description = "Remote control for the NAD C 338 amplifier"
            modules("jdk.unsupported", "jdk.crypto.ec", "jdk.accessibility") // HTTPS for the update check; screen readers on Windows
            macOS {
                packageVersion = appVersion.get().replace(Regex("^0\\."), "1.") // macOS packages cannot start with 0; the app itself shows appVersion
                bundleID = "io.github.benoit-prentout.nadremote"
                iconFile = file("icons/icon.icns")
                minimumSystemVersion = "13.0"
                appCategory = "public.app-category.music"
                // macOS asks before an app may reach other devices at home
                infoPlist { extraKeysRawXml = "<key>NSLocalNetworkUsageDescription</key><string>Finds and controls your amp on your home network.</string>" }
            }
            windows {
                iconFile = file("icons/icon.ico")
                perUserInstall = true // no administrator needed
                menu = true
                upgradeUuid = "6f0d3c0e-6a0b-4d0e-9d39-0c338c338a11" // never change it: a new version finds the old one by it
            }
            linux {
                packageName = "remote-for-nad-c338"
                iconFile = file("icons/icon.png")
                appCategory = "sound"
                menuGroup = "AudioVideo"
                shortcut = true
            }
        }
    }
}
