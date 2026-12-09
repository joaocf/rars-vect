# Example 1: Packed 8-bit Unsigned Saturating Pixel Brightness
# Demonstrates .option arch, +p, pli.b, padd.b, psaddu.b, pabd.b, and vxsat.

.option arch, +p

.data
pixels: .byte 100, 200, 240, 250

.text
.globl main
main:
    lw t0, pixels             # t0 = [250, 240, 200, 100] (bytes 3..0)
    pli.b t1, 30              # t1 = [30, 30, 30, 30]

    padd.b t2, t0, t1         # wrapping add: 240+30 wraps to 14, 250+30 wraps to 24
    psaddu.b t3, t0, t1       # saturating unsigned add: [255, 255, 230, 130]
    csrr s0, vxsat            # s0 = 1 (saturation occurred)

    pabdu.b t4, t3, t0        # per-lane delta: [5, 15, 30, 30]

    # Print saturated bytes (lane 0..3): 130 230 255 255
    li t5, 4
    mv t6, t3
print_loop:
    andi a0, t6, 0xFF
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall
    srli t6, t6, 8
    addi t5, t5, -1
    bnez t5, print_loop

    # Print vxsat flag: vxsat=1
    li a0, '\n'
    li a7, 11
    ecall
    mv a0, s0
    li a7, 1
    ecall
    li a0, '\n'
    li a7, 11
    ecall

    li a7, 93
    li a0, 0
    ecall
