@Library('ci-tools') _

node {
    stage('Greet') {
        sayHello('Jenkins')
    }

    runTestStage('Test from Library')

    runChecksStage('ci-tools', [
        'echo "Lint OK"',
        'echo "Unit tests OK"'
    ])
}
