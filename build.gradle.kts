plugins {
    application
}

group = "io.github.bekk3r1337"
version = "2.0.0"

base {
    archivesName.set("purpleshift-match-pro")
}

repositories {
    maven {
        url = uri("https://repo1.maven.org/maven2")
    }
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

dependencies {
    val javafxVersion = "21.0.2"
    val osName = System.getProperty("os.name").lowercase()
    val platform = when {
        osName.contains("win") -> "win"
        osName.contains("mac") -> "mac"
        else -> "linux"
    }
    implementation("org.openjfx:javafx-controls:$javafxVersion:$platform")
    implementation("org.openjfx:javafx-media:$javafxVersion:$platform")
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
        "--win-dir-chooser"
    )
}
