plugins {
    id("com.gradleup.shadow") version "9.6.1"
}

dependencies {
    implementation(project(":api"))
    implementation("com.zaxxer:HikariCP:7.1.0") {
        exclude(group = "org.slf4j", module = "slf4j-api")
    }

    compileOnly("dev.folia:folia-api:26.3.build.31-stable")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }
    compileOnly("me.clip:placeholderapi:2.12.3")

    testImplementation("dev.folia:folia-api:26.3.build.31-stable")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks {
    jar {
        enabled = false
    }

    shadowJar {
        archiveBaseName.set("CreamCurrency")
        archiveClassifier.set("")
        relocate("com.zaxxer.hikari", "com.agevate.creamcurrency.libs.hikari")
        exclude("META-INF/versions/*/module-info.class", "module-info.class")
    }

    build {
        dependsOn(shadowJar)
    }
}
