def call(String stageName = 'Library Test') {
    stage(stageName) {
        echo "Running test operation in stage '${stageName}'..."
        sh 'echo "Test passed!"'
    }
}
