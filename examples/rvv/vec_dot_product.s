# Example 3: Integer Dot Product using Vector Multiply and Reduction
# Computes sum(a[i] * b[i]) = 1*5 + 2*6 + 3*7 + 4*8 = 70.

.data
N:      .word 4
vec_a:  .word 1, 2, 3, 4
vec_b:  .word 5, 6, 7, 8

.text
.globl main
main:
    lw t0, N
    la t1, vec_a
    la t2, vec_b

    # Initialize scalar accumulator in v4[0] = 0
    vsetivli zero, 1, e32, m1, ta, ma
    vmv.v.i v4, 0

loop:
    vsetvli t3, t0, e32, m1, ta, ma
    vle32.v v1, (t1)
    vle32.v v2, (t2)
    vmul.vv v3, v1, v2
    vredsum.vs v4, v3, v4     # v4[0] += sum(v3)

    slli t4, t3, 2
    add t1, t1, t4
    add t2, t2, t4
    sub t0, t0, t3
    bnez t0, loop

    vmv.x.s a0, v4            # extract result (70)
    li a7, 1
    ecall
    li a0, '\n'
    li a7, 11
    ecall

    li a7, 93
    li a0, 0
    ecall
