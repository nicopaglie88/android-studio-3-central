fun main() {
    check(clampPercent(-1) == 0) { "Expected -1 to clamp to 0" }
    check(clampPercent(0) == 0) { "Expected 0 to stay 0" }
    check(clampPercent(42) == 42) { "Expected 42 to stay 42" }
    check(clampPercent(100) == 100) { "Expected 100 to stay 100" }
    check(clampPercent(101) == 100) { "Expected 101 to clamp to 100" }
    check(clampPercent(Int.MIN_VALUE) == 0) { "Expected Int.MIN_VALUE to clamp to 0" }
    check(clampPercent(Int.MAX_VALUE) == 100) { "Expected Int.MAX_VALUE to clamp to 100" }
    println("PASS: 7/7 clampPercent checks")
}
