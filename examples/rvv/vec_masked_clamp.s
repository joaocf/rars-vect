# Example 4: Masked Vector Clamping (replace negative values with 0, >100 with 100)
# Demonstrates vector comparisons (vmslt.vx, vmsgt.vx) and masked vmv.v.x (v0.t).

.data
N:      .word 6
vals:   .word -5, 42, 150, 0, -20, 99

.text
.globl main
main:
    lw t0, N
    la t1, vals
    li t4, 100

loop:
    vsetvli t2, t0, e32, m1, ta, ma
    vle32.v v1, (t1)

    vmslt.vx v0, v1, zero     # mask: v1[i] < 0
    vmv.v.i v2, 0
    vmerge.vvm v1, v1, v2, v0 # clamp < 0 to 0

    vmsgt.vx v0, v1, t4       # mask: v1[i] > 100
    vmerge.vxm v1, v1, t4, v0 # clamp > 100 to 100

    vse32.v v1, (t1)

    slli t3, t2, 2
    add t1, t1, t3
    sub t0, t0, t2
    bnez t0, loop

    # Print clamped values: 0 42 100 0 0 99
    lw t0, N
    la t1, vals
print_loop:
    lw a0, (t1)
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall
    addi t1, t1, 4
    addi t0, t0, -1
    bnez t0, print_loop

    li a0, '\n'
    li a7, 11
    ecall
    li a7, 93
    li a0, 0
    ecall
