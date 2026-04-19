plugins {
    java
    kotlin("jvm") version "2.3.10"
    id("com.gradleup.shadow") version "9.4.1"
    application
}

group = "me.lukiiy"
version = "1.0-SNAPSHOT"
description = "Um bot customizado do Discord para RPGs. Pedido de Kanerko."

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.tomlj:tomlj:1.1.1")
    implementation("net.dv8tion:JDA:6.4.1") {
        exclude(module = "opus-java")
    }

    implementation(kotlin("stdlib"))
}

application {
    mainClass.set("me.lukiiy.kaneroll.MainKt")
}

tasks {
    shadowJar {
        mergeServiceFiles()
        archiveClassifier.set("")
        minimize()

        manifest {
            attributes["Main-Class"] = "me.lukiiy.kaneroll.MainKt"
        }
    }

    build { dependsOn(shadowJar) }

    jar { enabled = false }
    distZip { enabled = false }
    distTar { enabled = false }
    startScripts { enabled = false }
}

kotlin.jvmToolchain(21)