#stdout:10 20 1 11 1 5 -10 15 10 300 4 2 2 100\n
.data
pairs:  .word 10, 20, 30, 40, 50, 60, 70, 80
out_p:  .space 32
f_vals: .float 4.0, 0.25, -3.75, 2.9

.text
.globl main
main:
    # 1. Short vsetivli + vlseg2e32.v / vsseg2e32.v
    vsetivli t0, 4, e32
    la t0, pairs
    vlseg2e32.v v2, (t0)      # v2={10,30,50,70}, v3={20,40,60,80}
    vmv.x.s a0, v2            # 10
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    vmv.x.s a0, v3            # 20
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 2. Carry/borrow: vmadc.vv & vadc.vvm
    li t0, -1                 # 0xFFFFFFFF
    vmv.v.x v4, t0
    vmv.v.i v5, 1
    vmadc.vv v0, v4, v5       # carry out = 1 (v0 = 0b1111)
    vmv.x.s a0, v0
    andi a0, a0, 1            # 1
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    vmv.v.i v4, 5
    vadc.vvm v6, v4, v4, v0   # 5 + 5 + 1 = 11
    vmv.x.s a0, v6            # 11
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 3. vmsbc.vv & vsbc.vvm
    vmv.v.i v4, 2
    vmv.v.i v5, 5
    vmsbc.vv v0, v4, v5       # 2 < 5 -> borrow=1
    vmv.x.s a0, v0
    andi a0, a0, 1            # 1
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    vmv.v.i v4, 10
    vmv.v.i v5, 4
    vsbc.vvm v6, v4, v5, v0   # 10 - 4 - 1 = 5
    vmv.x.s a0, v6            # 5
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 4. vneg.v & vmset.m & vmclr.m
    vneg.v v7, v2             # v7[0] = -10
    vmv.x.s a0, v7
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    vmset.m v0                # v0 = 0b1111
    vcpop.m a0, v0            # 4? Wait: let's print 15 (0b1111)
    vmv.x.s a0, v0
    andi a0, a0, 15           # 15
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 5. vsext.vf2 (e16 -> e32)
    vsetivli t0, 4, e32
    li t0, -5
    vmv.v.x v8, t0            # 0xFFFFFFFB
    vsext.vf2 v9, v8          # sign-extends low 16 bits (-5) -> -5; neg -> 5; let's use +10:
    li t0, 0x0001000A         # upper 16=1, lower 16=10
    vmv.v.x v8, t0
    vzext.vf2 v9, v8          # zero-extends low 16 bits -> 10
    vmv.x.s a0, v9            # 10
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 6. vwredsum.vs (e16 -> e32): 4 elements of 50 + init 100 = 300
    vsetivli t0, 4, e16
    li t0, 50
    vmv.v.x v10, t0
    vsetivli t0, 4, e32
    li t0, 100
    vmv.s.x v11, t0
    vsetivli t0, 4, e16
    vwredsum.vs v12, v10, v11
    vsetivli t0, 4, e32
    vmv.x.s a0, v12           # 300
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 7. vfabs.v + vfrec7.v + vfrsqrt7.v + vfcvt.rtz.x.f.v
    la t0, f_vals
    vle32ff.v v14, (t0)       # {4.0, 0.25, -3.75, 2.9}
    vfabs.v v15, v14          # {4.0, 0.25, 3.75, 2.9}
    vfrec7.v v16, v15         # v16[1] ~= 4.0 -> slide down 1
    vslidedown.vi v16, v16, 1
    vfcvt.rtz.x.f.v v17, v16  # 4
    vmv.x.s a0, v17           # 4
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    vfrsqrt7.v v16, v15       # v16[1] = 1/sqrt(0.25) = 2.0
    vslidedown.vi v16, v16, 1
    vfcvt.rtz.x.f.v v17, v16  # 2
    vmv.x.s a0, v17           # 2
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    vslidedown.vi v15, v15, 3 # 2.9
    vfcvt.rtz.x.f.v v17, v15  # 2 (truncated toward zero)
    vmv.x.s a0, v17           # 2
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 8. vssrl.vi + vnclip.wi
    vsetivli t0, 4, e16
    li t0, 400
    vmv.v.x v18, t0
    vssrl.vi v18, v18, 2      # 400 >> 2 = 100
    vmv.x.s a0, v18           # 100
    li a7, 1
    ecall

    li a0, '\n'
    li a7, 11
    ecall

    li a7, 93
    li a0, 42
    ecall
