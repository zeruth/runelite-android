plugins { `java-library` }

dependencies {
    compileOnly(project(":client"))
    compileOnly("org.projectlombok:lombok:1.18.40")
    annotationProcessor("org.projectlombok:lombok:1.18.40")
}

sourceSets {
    main {
        java.srcDir("../third-party/rlhd/src/main/java")
        resources.srcDir("../third-party/rlhd/src/main/resources")
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(11)
    options.encoding = "UTF-8"
}

tasks.register<JavaExec>("dumpGlesShaderProbes") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("HdShaderProbeSources")
    systemProperty("hd.faceStorageBuffer", providers.gradleProperty("hd.faceStorageBuffer").getOrElse("false"))
    systemProperty("hd.vertexColors", providers.gradleProperty("hd.vertexColors").getOrElse("true"))
    args(rootProject.file("third-party/rlhd/src/main/resources/rs117/hd").absolutePath,
        layout.buildDirectory.dir("shader-probes").get().asFile.absolutePath)
}
