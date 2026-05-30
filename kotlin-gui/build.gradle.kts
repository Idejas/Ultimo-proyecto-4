plugins {
    kotlin("jvm") version "1.9.23"
    application
}

group = "verilang"
version = "1.0"

repositories {
    mavenCentral()
}

dependencies {
    implementation("com.google.code.gson:gson:2.10.1")
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
    kotlinOptions.jvmTarget = "1.8"
}

application {
    mainClass.set("VeriLangGUIKt")
}

// Fat JAR: embed all runtime dependencies so the app runs with plain `java -jar`
tasks.named<Jar>("jar") {
    manifest {
        attributes["Main-Class"] = "VeriLangGUIKt"
    }
    from(configurations.runtimeClasspath.get().map { if (it.isDirectory) it else zipTree(it) })
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}
