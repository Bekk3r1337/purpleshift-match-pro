plugins {
    application
    id("org.openjfx.javafxplugin") version "0.1.0"
}

group = "io.github.bekk3r1337"
version = "3.0.0"

base {
    archivesName.set("purpleshift-match-pro")
}

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

sourceSets {
    main {
        java {
            srcDirs("src/main/java")
        }
    }
}

javafx {
    version = "21.0.2"
    modules = listOf("javafx.controls", "javafx.media")
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
}

application {
    mainClass.set("purpleshift.ui.GameApp")
    applicationDefaultJvmArgs = listOf("-Dfile.encoding=UTF-8")
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    manifest {
        attributes["Main-Class"] = "purpleshift.ui.GameApp"
        attributes["Implementation-Version"] = project.version
    }
}

tasks.register<Exec>("packageWindows") {
    group = "distribution"
    description = "Builds a self-contained Windows EXE installer with jpackage"
    dependsOn(tasks.installDist)
    onlyIf { System.getProperty("os.name").lowercase().contains("win") }

    val inputDir = layout.buildDirectory.dir("install/${project.name}/lib")
    val outputDir = layout.buildDirectory.dir("installer")
    doFirst { outputDir.get().asFile.mkdirs() }

    commandLine(
        "jpackage",
        "--type", "exe",
        "--input", inputDir.get().asFile.absolutePath,
        "--dest", outputDir.get().asFile.absolutePath,
        "--name", "PurpleShift Match PRO",
        "--main-jar", "purpleshift-match-pro-${project.version}.jar",
        "--main-class", "purpleshift.ui.GameApp",
        "--icon", file("src/main/resources/images/app.ico").absolutePath,
        "--app-version", project.version.toString(),
        "--vendor", "Bekk3r",
        "--description", "Warehouse Match-3 adventure in the PurpleShift universe",
        "--java-options", "-Dfile.encoding=UTF-8",
        "--win-menu",
        "--win-shortcut",
        "--win-dir-chooser",
        "--win-per-user-install",
        "--win-upgrade-uuid", "6fdf16dc-6302-4d4a-b9a6-e0a63c27d3b8"
    )
}

val packageWindowsPortableImage by tasks.registering(Exec::class) {
    group = "distribution"
    description = "Builds a portable self-contained Windows application image"
    dependsOn(tasks.installDist)
    onlyIf { System.getProperty("os.name").lowercase().contains("win") }

    val inputDir = layout.buildDirectory.dir("install/${project.name}/lib")
    val outputDir = layout.buildDirectory.dir("portable-image")
    doFirst { outputDir.get().asFile.mkdirs() }
    commandLine(
        "jpackage",
        "--type", "app-image",
        "--input", inputDir.get().asFile.absolutePath,
        "--dest", outputDir.get().asFile.absolutePath,
        "--name", "PurpleShift Match PRO",
        "--main-jar", "purpleshift-match-pro-${project.version}.jar",
        "--main-class", "purpleshift.ui.GameApp",
        "--icon", file("src/main/resources/images/app.ico").absolutePath,
        "--app-version", project.version.toString(),
        "--vendor", "Bekk3r",
        "--description", "Warehouse Match-3 adventure in the PurpleShift universe",
        "--java-options", "-Dfile.encoding=UTF-8"
    )
}

tasks.register<Zip>("packageWindowsPortable") {
    group = "distribution"
    description = "Archives the portable Windows application"
    dependsOn(packageWindowsPortableImage)
    archiveFileName.set("PurpleShift-Match-PRO-${project.version}-portable.zip")
    destinationDirectory.set(layout.buildDirectory.dir("portable"))
    from(layout.buildDirectory.dir("portable-image"))
}
