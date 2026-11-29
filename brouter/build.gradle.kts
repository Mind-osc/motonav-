// Η μηχανή διαδρομών BRouter (MIT), καθαρή Java, μέσα στην εφαρμογή. Βλ. README.md.
plugins {
    `java-library`
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-nowarn")
    options.isWarnings = false
}
