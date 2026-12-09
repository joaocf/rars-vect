# Example 3: Q15 Fixed-Point Multiply, Averaging, and Clipping
# Demonstrates pmulq.h, pmulqr.h, paadd.h, and psati.h.

.option arch, +p

.data
q15_a: .half 0x4000, 0x8000   # {+0.5, -1.0} in Q15
q15_b: .half 0x4000, 0x8000   # {+0.5, -1.0} in Q15

.text
.globl main
main:
    lw t0, q15_a
    lw t1, q15_b

    # Q15 saturating multiply:
    #   lane 0: 0.5 * 0.5 = 0.25 -> 0x2000 (8192)
    #   lane 1: (-1.0) * (-1.0) saturates to 0x7FFF (32767), vxsat = 1
    pmulq.h t2, t0, t1
    csrr s0, vxsat

    # Averaging add of {1000, -100} and {2000, 300} -> {1500, 100}
    li t3, 0xFF9C03E8         # {-100, 1000}
    li t4, 0x012C07D0         # {300, 2000}
    paadd.h t5, t3, t4        # {100, 1500}

    # Clip halfwords to signed 8-bit [-128, 127] (n = 7) -> {100, 127}
    psati.h t6, t5, 7

    # Print lane 0 of t2 (8192), lane 1 of t2 (32767), lane 0 of t6 (127), lane 1 of t6 (100)
    slli a0, t2, 16
    srai a0, a0, 16
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    srai a0, t2, 16
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    slli a0, t6, 16
    srai a0, a0, 16
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    srai a0, t6, 16
    li a7, 1
    ecall
    li a0, '\n'
    li a7, 11
    ecall

    li a7, 93
    li a0, 0
    ecall
