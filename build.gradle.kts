plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

group = "dev.cookieduels"
version = "1.2.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Paper bundles org.xerial:sqlite-jdbc, so no shading is needed.
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
}

java {
    // Compile for Java 21 (what Paper 1.21.11 requires) from whatever JDK runs Gradle.
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("plugin.yml") { expand(props) }
}

tasks.jar {
    archiveBaseName.set("CookieDuels")
}

tasks.runServer {
    minecraftVersion("1.21.11")
}
