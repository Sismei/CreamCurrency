plugins {
    `java-library`
    `maven-publish`
}

base {
    archivesName.set("creamcurrency-api")
}

dependencies {
    compileOnly("dev.folia:folia-api:26.3.build.31-stable")
}

java {
    withSourcesJar()
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "creamcurrency-api"
        }
    }
}
