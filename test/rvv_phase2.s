#stdout:10 15 4 3 1 40 3 22 10 30 300 200 255 15\n
.data
f_a:    .float 1.5, 2.5, 3.5, 4.5
f_b:    .float 0.5, 1.5, 2.5, 3.5
i_a:    .word 10, 20, 30, 40
idx:    .word 3, 2, 1, 0

.text
.globl main
main:
    # 1. Vector FP: vfadd.vv + vfredusum.vs -> (1.5+0.5)+(2.5+1.5)+(3.5+2.5)+(4.5+3.5) = 2+4+6+8 = 20 -> /2 = 10
    vsetivli t0, 4, e32, m1, ta, ma
    la t0, f_a
    la t1, f_b
    vle32.v v1, (t0)
    vle32.v v2, (t1)
    vfadd.vv v3, v1, v2       # {2.0, 4.0, 6.0, 8.0}
    li t2, 0x3F000000         # 0.5f
    fmv.w.x f0, t2
    vfmul.vf v3, v3, f0       # {1.0, 2.0, 3.0, 4.0}
    vmv.v.i v4, 0             # 0.0f
    vfredusum.vs v5, v3, v4   # v5[0] = 10.0f
    vfcvt.x.f.v v5, v5        # v5[0] = 10
    vmv.x.s a0, v5
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 2. Integer reduction + vid.v: v6 = {0, 1, 2, 3}, v7 = {3} -> vredsum = 6 + 9? Wait: {0,1,2,3} + 3 = 9; let's do 6+9=15
    vid.v v6                  # {0, 1, 2, 3}
    li t0, 9
    vmv.s.x v7, t0
    vredsum.vs v8, v6, v7     # 9 + 0 + 1 + 2 + 3 = 15
    vmv.x.s a0, v8
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 3. Mask ops: v6={0,1,2,3}, vmseq.vi v0, v6, 2 -> bit 2; vmand/vmor -> test vcpop.m & vfirst.m
    # v9 = {1, 2, 3, 4}, vmsgt.vi v10, v9, 1 -> bits 1,2,3 (pop=3, first=1)
    # Wait: let's test vmslt.vi v10, v6, 4 -> bits 0,1,2,3 (pop=4)
    vmsle.vi v10, v6, 3
    vcpop.m a0, v10           # 4
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 4. vmand.mm: v10 (0b1111) & v11 (0b1110 from vmsgt.vi v6, 0) -> 0b1110 (pop=3, first=1)
    vmsgt.vi v11, v6, 0
    vmand.mm v12, v10, v11
    vcpop.m a0, v12           # 3
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    vfirst.m a0, v12          # 1
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 5. vrgather.vv: i_a={10,20,30,40}, idx={3,2,1,0} -> v15={40,30,20,10} -> vmv.x.s = 40
    la t0, i_a
    la t1, idx
    vle32.v v13, (t0)
    vle32.v v14, (t1)
    vrgather.vv v15, v13, v14 # {40, 30, 20, 10}
    vmv.x.s a0, v15           # 40
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 6. vcompress.vm: v13={10,20,30,40}, v12=0b1110 -> {20, 30, 40}; vslidedown.vi by 1 -> {30, 40, ...} -> viota.m on v12 -> {0,0,1,2} -> vmv.x.s?
    # Let's do viota.m v16, v12 -> {0, 0, 1, 2}, vslidedown.vi v16, v16, 3 -> v16[0] = 2 -> +1 = 3
    viota.m v16, v12          # {0, 0, 1, 2}
    vslidedown.vi v16, v16, 3 # v16[0] = 2
    vmv.x.s a0, v16
    addi a0, a0, 1            # 3
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 7. vslide1up.vx: v13={10,20,30,40}, t0=22 -> {22,10,20,30} -> vmv.x.s = 22, vslidedown.vi by 1 -> 10
    li t0, 22
    vslide1up.vx v17, v13, t0 # {22, 10, 20, 30}
    vmv.x.s a0, v17           # 22
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    vslidedown.vi v17, v17, 1 # {10, 20, 30, 0}
    vmv.x.s a0, v17           # 10
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 8. vcompress.vm: v13={10,20,30,40} with mask v12=0b1110 -> {20,30,40}; vslidedown.vi by 1 -> 30
    vcompress.vm v18, v13, v12 # {20, 30, 40, ...}
    vslidedown.vi v18, v18, 1  # v18[0] = 30
    vmv.x.s a0, v18            # 30
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 9. Widening & Narrowing (e16 -> e32 -> e16):
    vsetivli t0, 4, e16, m1, ta, ma
    li t0, 200
    vmv.v.x v20, t0           # {200, 200, 200, 200}
    li t1, 100
    vwaddu.vx v22, v20, t1    # {300, 300, 300, 300} (e32)
    vnsrl.wi v24, v22, 0      # {300, ...} (e16)
    vmv.x.s a0, v24           # 300
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    li t0, 20
    li t1, 10
    vmv.v.x v20, t0
    vmv.v.x v21, t1
    vwmul.vv v22, v20, v21    # 200 (e32)
    vnsrl.wi v24, v22, 0
    vmv.x.s a0, v24           # 200
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    # 10. Fixed-point saturating & averaging (e8):
    vsetivli t0, 4, e8, m1, ta, ma
    li t0, 250
    vmv.v.x v20, t0
    vsaddu.vi v21, v20, 15    # saturates to 255
    vmv.x.s a0, v21
    andi a0, a0, 0xFF         # 255
    li a7, 1
    ecall
    li a0, ' '
    li a7, 11
    ecall

    li t0, 10
    li t1, 20
    vmv.v.x v20, t0
    vmv.v.x v21, t1
    vaaddu.vv v22, v20, v21   # (10 + 20) / 2 = 15
    vmv.x.s a0, v22           # 15
    li a7, 1
    ecall

    li a0, '\n'
    li a7, 11
    ecall

    li a7, 93
    li a0, 42
    ecall
