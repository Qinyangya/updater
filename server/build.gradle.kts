plugins {
    kotlin("jvm") version "2.2.21"
    application
}

group = "cyou.kw92.updater"
version = "1.0.0-SNAPSHOT"

repositories {
    maven { url = uri("https://maven.aliyun.com/repository/public") }
    mavenCentral()
}

val vertxVersion = "5.0.5"

application {
    mainClass = "cyou.kw92.updater.MainKt"
}

dependencies {
    implementation(platform("io.vertx:vertx-stack-depchain:$vertxVersion"))
    implementation("io.vertx:vertx-web")
    implementation("io.vertx:vertx-web-client")
    implementation("io.vertx:vertx-lang-kotlin")
    implementation("io.vertx:vertx-lang-kotlin-coroutines")
    implementation("org.slf4j:slf4j-simple:2.0.17")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.20.1")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.20.1")
}

val copyDependencies by tasks.registering(Copy::class) {
    group = "build"
    description = "Copy runtime dependencies to build/libs/lib"
    from(configurations.runtimeClasspath)
    into(layout.buildDirectory.dir("libs/lib"))
}

tasks.jar {
    dependsOn(copyDependencies)
    outputs.upToDateWhen { false }
    doFirst {
        manifest {
            attributes(
                "Main-Class" to application.mainClass.get(),
                "Class-Path" to configurations.runtimeClasspath.get().files.joinToString(" ") { "lib/${it.name}" }
            )
        }
    }
}
