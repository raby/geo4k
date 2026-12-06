plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.maven.publish)
}

group = "com.digitalbluebird"
version = "0.3.0"

repositories {
    mavenCentral()
}

// Maven Central (Central Portal) publishing. A pushed version tag publishes through
// .github/workflows/release.yml, using the four repository secrets described in PUBLISHING.md
// (the Central credentials and the in-memory signing key). Central Portal takes releases only, so the
// version must be off -SNAPSHOT when tagged. Signing runs only on publish tasks, so `./gradlew build`
// needs no keys.
mavenPublishing {
    publishToMavenCentral() // the Central Portal; plugin 0.34+ has no other host
    signAllPublications()
    coordinates(group.toString(), "geo4k", version.toString())
    pom {
        name.set("geo4k")
        description.set("Lightweight geofencing and point-in-polygon for the JVM and the browser.")
        url.set("https://github.com/raby/geo4k")
        licenses {
            license {
                name.set("MIT License")
                url.set("https://opensource.org/licenses/MIT")
                distribution.set("repo")
            }
        }
        developers {
            developer {
                id.set("raby")
                name.set("Raby Whyte")
                url.set("https://digitalbluebird.com")
            }
        }
        scm {
            url.set("https://github.com/raby/geo4k")
            connection.set("scm:git:https://github.com/raby/geo4k.git")
            developerConnection.set("scm:git:ssh://git@github.com/raby/geo4k.git")
        }
    }
}

kotlin {
    explicitApi()
    jvmToolchain(21)

    jvm()

    js {
        outputModuleName.set("geo4k")
        browser()
        binaries.executable() // webpack a browser bundle exposing the @JsExport playground API
    }

    sourceSets {
        // The library (commonMain) is pure Kotlin stdlib, so it compiles to every target.
        jvmTest.dependencies {
            implementation(kotlin("test-junit5"))
            implementation(libs.assertk)
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
