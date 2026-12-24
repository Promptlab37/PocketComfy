
plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)

        javaParameters.set(true)
    }
}

sourceSets {
    named("main") { java.srcDir("src/soukrome/main/kotlin") }
    named("test") {
        java.srcDir("src/soukrome/test/kotlin")
        resources.srcDir("src/soukrome/test/resources")
    }
}

dependencies {

    api("org.json:json:20240303")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")

    api("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
}
