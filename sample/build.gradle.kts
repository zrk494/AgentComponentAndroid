plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

dependencies {
    implementation(project(":agent-core"))
    implementation(project(":agent-llm"))
    implementation(project(":agent-tools"))
    implementation(project(":agent-memory"))
    implementation(project(":agent-rag"))
    implementation(libs.langchain4j.core)
    implementation(libs.langchain4j)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.okhttp)
    implementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit.jupiter)
}

application {
    mainClass.set("com.you.agent.sample.MainKt")
}

tasks.test { useJUnitPlatform() }
