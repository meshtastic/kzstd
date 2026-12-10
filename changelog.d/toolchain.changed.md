- Built and published with the Kotlin Toolchain instead of Gradle. The
  coordinates, the wasm artifact ids and the ABI dumps are unchanged from 0.2.2.
- Kotlin 2.5.0. A consumer compiling Native or Wasm targets needs Kotlin 2.5;
  the JVM artifact is still Java 17 bytecode.
- zstd-jni 1.6.0-1 for the JVM interop tests, still a test-only oracle.
