R="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/.toolchain"
export JAVA_HOME="$R/jdk17" ANDROID_HOME="$R/android" ANDROID_SDK_ROOT="$R/android" GRADLE_HOME="$R/gradle"
export PATH="$JAVA_HOME/bin:$GRADLE_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
