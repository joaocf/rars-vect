# Example 4: RV32 Register-Pair 64-bit Packed SIMD
# Demonstrates even-numbered register pairs (a0:a1, a2:a3, a4:a5, s2:s3)
# with pli.db, padd.dh, psadd.dh, and psext.dh.b.

.option arch, +p

.data
bytes_lo: .byte -10, 0, 20, 0
bytes_hi: .byte -30, 0, 40, 0

.text
.globl main
main:
    # Load 64-bit register pair a0:a1 = {-30, 0, 40, 0 | -10, 0, 20, 0}
    lw a0, bytes_lo
    lw a1, bytes_hi

    # Sign-extend even bytes into 4x16-bit halfwords in pair a2:a3 = {40, -30, 20, -10}
    psext.dh.b a2, a0

    # Load packed halfword bias {100, 100, 100, 100} into pair a4:a5
    pli.dh a4, 100

    # 4x16-bit packed add across register pairs: s2:s3 = {140, 70, 120, 90}
    padd.dh s2, a2, a4

    # Print all 4 halfword lanes from s2 (lanes 0,1) and s3 (lanes 2,3): 90 120 70 140
    slli a0, s2, 16
    srai a0, a0, 16
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    srai a0, s2, 16
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    slli a0, s3, 16
    srai a0, a0, 16
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    srai a0, s3, 16
    li a7, 1
    ecall
    li a0, '\n'
    li a7, 11
    ecall

    li a7, 93
    li a0, 0
    ecall
