package com.example.ci

class TestRunner implements Serializable {
    private final def steps
    private final String targetName

    TestRunner(def steps, String targetName) {
        this.steps = steps
        this.targetName = targetName
    }

    String formatSummary(int passedCount) {
        return "[${targetName}] Passed checks: ${passedCount}"
    }

    void runChecks(List<String> commands) {
        steps.echo "Starting ${commands.size()} check(s) for ${targetName}"
        for (String cmd : commands) {
            steps.sh cmd
        }
        steps.echo formatSummary(commands.size())
    }
}
