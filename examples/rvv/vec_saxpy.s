# Example 2: Single-Precision Floating-Point SAXPY (y[i] = a * x[i] + y[i])
# Demonstrates Zve32f vector-scalar multiply-accumulate (vfmacc.vf).

.data
N:      .word 4
alpha:  .float 2.5
vec_x:  .float 1.0, 2.0, 3.0, 4.0
vec_y:  .float 10.0, 20.0, 30.0, 40.0

.text
.globl main
main:
    lw t0, N
    flw f0, alpha, t6
    la t1, vec_x
    la t2, vec_y

loop:
    vsetvli t3, t0, e32, m1, ta, ma
    vle32.v v1, (t1)
    vle32.v v2, (t2)
    vfmacc.vf v2, f0, v1      # v2 = alpha * v1 + v2
    vse32.v v2, (t2)

    slli t4, t3, 2
    add t1, t1, t4
    add t2, t2, t4
    sub t0, t0, t3
    bnez t0, loop

    # Print results: 12.5 25.0 37.5 50.0
    lw t0, N
    la t2, vec_y
print_loop:
    flw fa0, (t2)
    li a7, 2                  # print float
    ecall
    li a0, ' '
    li a7, 11
    ecall
    addi t2, t2, 4
    addi t0, t0, -1
    bnez t0, print_loop

    li a0, '\n'
    li a7, 11
    ecall
    li a7, 93
    li a0, 0
    ecall
