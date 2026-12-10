import com.example.ci.TestRunner

def call(String targetName = 'app', List<String> commands = ['echo "Unit check OK"']) {
    stage("Checks: ${targetName}") {
        def runner = new TestRunner(this, targetName)
        runner.runChecks(commands)
    }
}
