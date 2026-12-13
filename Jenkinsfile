@Library('nstut-ci') _

// NeoForm forks JVMs outside the Gradle daemon. Size their defaults for
// the 4 GiB Windows job, while keeping explicit tool heap flags effective.
if (env.JOB_NAME == 'UpperMoon0-main/Firstworks/main' && env.BRANCH_NAME == 'main' && !env.CHANGE_ID) {
    env.JAVA_TOOL_OPTIONS = '-XX:MaxRAM=4096m -XX:ActiveProcessorCount=2'
}

nstutFirstworks()
