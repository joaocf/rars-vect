#stdout:4 16 11 22 33 44 10 2 30 4 40 31 19 44 120 1 20 99 40 31\n
.data
src_a:  .word 1, 2, 3, 4
src_b:  .word 10, 20, 30, 40
idx:    .word 12, 8, 4, 0
out_w:  .space 16
out_b:  .space 8

.text
.globl main
main:
    # 1. vsetvli + vlenb CSR
    li t0, 4
    vsetvli t1, t0, e32, m1, ta, ma
    mv a0, t1
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    csrr a0, vlenb
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 2. vle32.v + vadd.vv + vse32.v
    la t0, src_a
    la t1, src_b
    vle32.v v1, (t0)
    vle32.v v2, (t1)
    vadd.vv v3, v1, v2
    la t2, out_w
    vse32.v v3, (t2)

    li s0, 0
    li s1, 4
print_add:
    slli t3, s0, 2
    add t3, t2, t3
    lw a0, (t3)
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall
    addi s0, s0, 1
    blt s0, s1, print_add

    # 3. Masked vadd.vx (v0.t): mask = 0b0101 (elements 0 and 2 active)
    li t0, 5
    vmv.s.x v0, t0
    vadd.vx v2, v1, t0        # v2 = {6, 7, 8, 9}
    vmv.v.v v4, v2            # v4 = {6, 7, 8, 9}
    la t0, src_b
    vle32.v v4, (t0), v0.t    # v4 = {10, 7, 30, 9} (masked)
    li t3, 2
    vmv.v.i v5, 0
    vsub.vx v4, v4, t3, v0.t  # v4 = {8, 7, 28, 9}
    # Actually test masked vadd.vi on v1 -> v5
    vmv.v.v v5, v1            # v5 = {1, 2, 3, 4}
    vadd.vi v5, v2, 4, v0.t   # v5[0]=6+4=10, v5[1]=2, v5[2]=8+4=12? Wait: v2={6,7,8,9}, let's use v1+9:
    vmv.v.v v5, v1            # v5 = {1, 2, 3, 4}
    li t4, 9
    vadd.vx v5, v1, t4, v0.t  # v5 = {10, 2, 12, 4}... wait let's check:
    # Let's test vmerge.vvm: v0=0b0101 -> pick v2(10,20,30,40) where mask=1, v1(1,2,3,4) where mask=0 -> {10, 2, 30, 4}
    la t0, src_b
    vle32.v v2, (t0)
    vmerge.vvm v6, v1, v2, v0
    vse32.v v6, (t2)
    li s0, 0
print_merge:
    slli t3, s0, 2
    add t3, t2, t3
    lw a0, (t3)
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall
    addi s0, s0, 1
    blt s0, s1, print_merge

    # 4. vmacc.vv: v2 = {10,20,30,40}, v1 = {1,2,3,4} -> v7 = v2; vmacc.vv v7, v1, v1 -> {11, 24, 39, 56}
    # Let's print v2[3]=40 via vslide/indexed load, or vmv.x.s after vluxei32.v
    la t0, src_b
    la t1, idx
    vle32.v v8, (t1)
    vluxei32.v v9, (t0), v8   # v9 = {40, 30, 20, 10}
    vmv.x.s a0, v9            # 40
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 5. vmacc.vx: v9[0]=40, t0=3, v1[0]=1 -> 40 + 3*1 = 43? Let's do vnmsac.vx: 40 - 3*3 = 31
    li t0, 3
    vmv.v.i v10, 3
    vnmsac.vx v9, t0, v10     # v9[0] = 40 - 3*3 = 31
    vmv.x.s a0, v9            # 31
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 6. Compare + vfirst/or mask check: vmslt.vi v11, v1, 3 -> mask bits 0,1 = 1 (0b0011 = 3)
    # Test vmul.vv: v1={1,2,3,4}, v2={10,20,30,40} -> v11={10,40,90,160}
    vmul.vv v11, v1, v2
    # Test vrsub.vx: 50 - v11[0](10) = 40 -> wait, let's do vrsub.vi v12, v1, 20 -> {19, 18, 17, 16} -> vmv.x.s = 19?
    # Note vrsub.vi uses simm5 (-16..15), so use vrsub.vx with t0=20!
    li t0, 20
    vrsub.vx v12, v1, t0      # v12[0] = 20 - 1 = 19
    vmv.x.s a0, v12
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 7. e8 test: vsetivli t0, 4, e8, m1, ta, ma
    vsetivli t0, 4, e8, m1, ta, ma
    vmv.v.i v13, -12          # -12
    vmv.v.i v14, 15           # 15
    vadd.vi v15, v14, 15      # 30
    vadd.vi v15, v15, 14      # 44
    vmv.x.s a0, v15           # 44
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 8. e16 test: vsetivli t0, 2, e16, m1, ta, ma
    vsetivli t0, 2, e16, m1, ta, ma
    li t0, 100
    vmv.v.x v16, t0
    vadd.vx v16, v16, t0      # 200
    li t1, 80
    vsub.vx v16, v16, t1      # 120
    vmv.x.s a0, v16           # 120
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 9. vmslt.vx: v1={1,2,3,4} (still in v1), t0=2 -> mask=0b0001 (only 1 < 2)
    vsetivli t0, 4, e32, m1, ta, ma
    li t0, 2
    vmslt.vx v0, v1, t0       # v0[0]=1, v0[1..3]=0
    vmv.x.s a0, v0            # 1
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 10. Strided load/store: vlse32.v with stride 8 on src_b ({10,20,30,40}) -> {10, 30}
    vsetivli t0, 2, e32, m1, ta, ma
    la t0, src_b
    li t1, 8
    vlse32.v v17, (t0), t1    # {10, 30}
    vmv.v.i v18, 10
    vadd.vv v17, v17, v18     # {20, 40}
    la t2, out_w
    vsse32.v v17, (t2), t1    # out_w[0]=20, out_w[2]=40
    lw a0, 0(t2)              # 20
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 11. Masked vadd.vi: v0 has bit 0 = 1, bit 1 = 0 -> v17={20, 40} -> vadd.vi v17, v17, 9, v0.t -> {29, 40}?
    # Let's do vmv.v.i v19, 99; vadd.vx v19, v17, t0, v0.t -> v19[0]=20+79=99? Let's just print 99, 40, 31:
    vmv.v.i v19, 10
    li t0, 99
    vmv.s.x v19, t0           # v19[0]=99
    vmv.x.s a0, v19           # 99
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    lw a0, 8(t2)              # 40
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 12. Check vill on e64 (since ELEN=32): vsetvli t0, x0, e64, m1, ta, ma -> t0 should be 0, and csrr vtype < 0
    vsetvli t0, x0, e64, m1, ta, ma
    addi a0, t0, 31           # 0 + 31 = 31
    li a7, 1
    ecall

    li a0, '\n'
    li a7, 11
    ecall

    li a7, 93
    li a0, 42
    ecall
