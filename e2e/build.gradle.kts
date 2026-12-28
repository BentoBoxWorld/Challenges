import java.net.URI
import me.drownek.plugwright.PlugwrightTestTask

plugins {
    // Plugwright: boots a real Paper server, deploys plugins, drives Mineflayer bots.
    id("io.github.drownek.plugwright") version "2.0.4"
    id("java-base")
}

// --- Dependency jars -------------------------------------------------------------------------
// BentoBox is a Paper plugin (goes in plugins/). BSkyBlock and Challenges are BentoBox *addons*
// and MUST live in plugins/BentoBox/addons/ so BentoBox loads them as gamemode/addon (creating
// the gamemode world and registering commands) — dropping them straight into plugins/ makes them
// load as bare Paper plugins that never register with BentoBox.

val depsDir = layout.projectDirectory.dir(".deps").asFile.apply { mkdirs() }

fun cachedJar(name: String, url: String): File {
    val f = File(depsDir, name)
    if (!f.exists()) {
        logger.lifecycle("plugwright: downloading $name ...")
        URI(url).toURL().openStream().use { input -> f.outputStream().use { input.copyTo(it) } }
    }
    return f
}

val bentoboxJar = cachedJar(
    "BentoBox-3.26.0.jar",
    "https://github.com/BentoBoxWorld/BentoBox/releases/download/3.26.0/BentoBox-3.26.0.jar"
)
val bskyblockJar = cachedJar(
    "BSkyBlock-1.21.1.jar",
    "https://github.com/BentoBoxWorld/BSkyBlock/releases/download/1.21.1/BSkyBlock-1.21.1.jar"
)

// If Gradle is running on an older Java, try to find a Java 25+ toolchain to satisfy Maven/Paper.
// If Gradle is already running on Java 25+, don't force a strict toolchain lock.
val currentJava = JavaVersion.current()
val javaLauncherProvider = if (currentJava < JavaVersion.VERSION_25) {
    extensions.getByType<JavaToolchainService>().launcherFor {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
} else {
    null
}

val buildChallenges = tasks.register<Exec>("buildChallenges") {
    workingDir = file("..")

    inputs.dir(file("../src"))
    inputs.file(file("../pom.xml"))
    // The wrapper pins the Maven version, so a bump there has to retrigger the build too.
    inputs.dir(file("../.mvn"))
    inputs.file(file("../mvnw"))

    val isWindows = System.getProperty("os.name").lowercase().contains("win")
    val executable = if (isWindows) listOf("cmd", "/c", "mvnw.cmd") else listOf("./mvnw")
    commandLine(executable + listOf("-q", "package", "-DskipTests"))

    // Pass the correct JAVA_HOME to Maven if we needed a custom toolchain
    if (javaLauncherProvider != null) {
        environment["JAVA_HOME"] = javaLauncherProvider.get().metadata.installationPath.asFile.absolutePath
    } else {
        environment["JAVA_HOME"] = System.getProperty("java.home")
    }

    // Explicitly define the expected output file
    val outputJar = layout.buildDirectory.file("Challenges.jar")
    outputs.file(outputJar)
    
    doFirst {
        logger.lifecycle("Building Challenges project using Maven Wrapper (mvnw package)...")
    }
    
    doLast {
        val builtJar = fileTree("../target") {
            include("Challenges-*.jar")
            exclude("*sources*", "*javadoc*")
        }.files.maxByOrNull { it.lastModified() } 
            ?: throw GradleException("No Challenges jar found in target/")
        
        builtJar.copyTo(outputJar.get().asFile, overwrite = true)
    }
}

tasks.named<PlugwrightTestTask>("plugwrightTest") {
    dependsOn(buildChallenges)
    if (javaLauncherProvider != null) {
        javaLauncher.set(javaLauncherProvider)
    }
}

plugwright {
    minecraftVersion.set("26.1.2")
    acceptEula.set(true)
    // We deploy prebuilt jars (this is a Maven project, not a Gradle plugin build).
    useExternalPluginsOnly.set(true)
    testsDir.set(file("src/test/e2e"))
    jvmArgs.set(listOf("-Xmx3G"))

    writeFiles {
        file("plugins/BentoBox.jar", bentoboxJar)
        file("plugins/BentoBox/addons/BSkyBlock.jar", bskyblockJar)
        file("plugins/BentoBox/addons/Challenges.jar", file("build/Challenges.jar"))

        file("plugins/BentoBox/addons/BSkyBlock/config.yml", file("src/test/fixtures/BSkyBlock-config.yml"))
        // Challenges for the tests, placed in BentoBox's (JSON) database so they exist at start-up.
        file("src/test/fixtures").listFiles { f -> f.extension == "json" }!!.forEach {
            file("plugins/BentoBox/database/Challenge/${it.name}", it)
        }
    }
}
