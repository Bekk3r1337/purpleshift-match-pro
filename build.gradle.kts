plugins {
    application
    id("org.openjfx.javafxplugin") version "0.0.13"
}

repositories {
    mavenCentral()
}

javafx {
    version = "21"
    modules = listOf(
        "javafx.controls",
        "javafx.fxml",
        "javafx.media"
    )
}
sourceSets {
    main {
        java {
            srcDirs("src/main/java")
        }
    }
}

application {
    mainClass.set("purpleshift.ui.GameApp")
}
