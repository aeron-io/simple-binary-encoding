package group_with_data_extension

// TEMP: CodeQL canary, checking this folder is scanned. Each function should raise an alert.

func codeqlCanaryNoop() {}

func codeqlCanaryUselessCall() {
	codeqlCanaryNoop()
}

func codeqlCanaryIdenticalComparison(a int) bool {
	return a == a
}

func codeqlCanaryDuplicateBranches(a int) int {
	if a > 0 {
		return 1
	} else {
		return 1
	}
}
