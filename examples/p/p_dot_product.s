# Example 2: Packed 16-bit and 8-bit Dot Products
# Demonstrates pm2add.h (2x16-bit MAC) and pm4add.b (4x8-bit MAC).

.option arch, +p

.data
vec_h_a: .half 10, -20, 30, -40
vec_h_b: .half 2, 3, -4, 5
vec_b_a: .byte 1, -2, 3, -4
vec_b_b: .byte 5, 6, 7, 8

.text
.globl main
main:
    # 4-element 16-bit dot product: 10*2 + (-20)*3 + 30*(-4) + (-40)*5 = 20 - 60 - 120 - 200 = -360
    la t0, vec_h_a
    la t1, vec_h_b
    lw t2, 0(t0)
    lw t3, 0(t1)
    pm2add.h s0, t2, t3       # 10*2 + (-20)*3 = -40
    lw t2, 4(t0)
    lw t3, 4(t1)
    pm2add.h s1, t2, t3       # 30*(-4) + (-40)*5 = -320
    add a0, s0, s1            # -360
    li a7, 1
    ecall

    li a0, ' '
    li a7, 11
    ecall

    # 4-element 8-bit dot product: 1*5 + (-2)*6 + 3*7 + (-4)*8 = 5 - 12 + 21 - 32 = -18
    lw t2, vec_b_a
    lw t3, vec_b_b
    pm4add.b a0, t2, t3       # -18
    li a7, 1
    ecall

    li a0, '\n'
    li a7, 11
    ecall

    li a7, 93
    li a0, 0
    ecall
