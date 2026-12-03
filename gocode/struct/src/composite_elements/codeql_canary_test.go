package composite_elements

// TEMP: CodeQL canary, checking this folder is scanned. Each function should raise an alert.

func codeqlTestCanaryNoop() {}

func codeqlTestCanaryUselessCall() {
	codeqlTestCanaryNoop()
}

func codeqlTestCanaryIdenticalComparison(a int) bool {
	return a == a
}

func codeqlTestCanaryDuplicateBranches(a int) int {
	if a > 0 {
		return 1
	} else {
		return 1
	}
}
