
plugins {
    id("org.jetbrains.kotlin.jvm")
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

application {
    mainClass.set("cz.promptlab.h3video.server.MainKt")
}

dependencies {

    implementation(project(":core"))

    testImplementation("junit:junit:4.13.2")
}

val verzeAppky: String = rootProject.file("app/build.gradle.kts").readText()
    .let { Regex("versionName\\s*=\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1) }
    ?: "?"

val verzeSoubor = layout.buildDirectory.file("generated/verze/pocketcomfy-verze.txt")

val zapisVerzi by tasks.registering {
    inputs.property("verze", verzeAppky)
    outputs.file(verzeSoubor)
    doLast {
        verzeSoubor.get().asFile.apply {
            parentFile.mkdirs()
            writeText(verzeAppky)
        }
    }
}

tasks.processResources {
    from(zapisVerzi)
}

val serverJar by tasks.registering(Jar::class) {
    group = "build"
    description = "Spustitelný JAR služby PocketComfy se všemi závislostmi."
    archiveFileName.set("pocketcomfy-core-server.jar")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = "cz.promptlab.h3video.server.MainKt"
        attributes["Implementation-Title"] = "pocketcomfy-core-server"
        attributes["Implementation-Version"] = verzeAppky
    }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from(configurations.runtimeClasspath.map { cp -> cp.map { if (it.isDirectory) it else zipTree(it) } })

    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/versions/9/module-info.class")
}

tasks.test {
    useJUnit()

    systemProperty("pocketcomfy.raw", rootProject.file("app/src/main/res/raw").absolutePath)
}
