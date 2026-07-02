plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit.jupiter)
    testImplementation(project(":agent-llm"))
    testImplementation(project(":agent-tools"))
    testImplementation(project(":agent-memory"))
    testImplementation(project(":agent-rag"))
    testImplementation(libs.langchain4j)
    testImplementation(libs.langchain4j.core)
    testImplementation(libs.okhttp.mockwebserver)
}

tasks.test { useJUnitPlatform() }
