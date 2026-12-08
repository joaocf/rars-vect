# Example 1: Vector-Length Agnostic Integer Array Addition (c[i] = a[i] + b[i])
# Demonstrates strip-mining with vsetvli, vle32.v, vadd.vv, and vse32.v.

.data
N:      .word 6
arr_a:  .word 10, 20, 30, 40, 50, 60
arr_b:  .word 1, 2, 3, 4, 5, 6
arr_c:  .space 24

.text
.globl main
main:
    lw t0, N                  # remaining element count
    la t1, arr_a              # ptr a
    la t2, arr_b              # ptr b
    la t3, arr_c              # ptr c

loop:
    vsetvli t4, t0, e32, m1, ta, ma
    vle32.v v1, (t1)
    vle32.v v2, (t2)
    vadd.vv v3, v1, v2
    vse32.v v3, (t3)

    slli t5, t4, 2            # bytes processed = vl * 4
    add t1, t1, t5
    add t2, t2, t5
    add t3, t3, t5
    sub t0, t0, t4
    bnez t0, loop

    # Print results: 11 22 33 44 55 66
    lw t0, N
    la t3, arr_c
print_loop:
    lw a0, (t3)
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall
    addi t3, t3, 4
    addi t0, t0, -1
    bnez t0, print_loop

    li a0, '\n'
    li a7, 11
    ecall
    li a7, 93
    li a0, 0
    ecall
