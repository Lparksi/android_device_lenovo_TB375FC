// DerpFest TB375FC 20261108 arm64 KeyLayoutMap::mapKey, after its prologue.
// Use the binary's existing getKey(scanCode,usageCode) instead of the inline copy.
// Same lookup, pointer checks, flags, logging, epilogue and not-found path.
.text
    bl getkey
    cbz x0, missing
    sub x0, x0, #20
    cbz x20, invalid
    and x8,x20,#3
    cbnz x8,invalid
    ldr w8,[x0,#20]
    cmp w8,#337
    b.ne store
    mov w9,#0x0601
    movk w9,#0x000c,lsl #16
    cmp w21,w9
    mov w9,#601
    csel w8,w9,w8,eq
    nop
    nop
    nop
    nop
store:
    str w8,[x20]
.org 0x231e38 - 0x231dbc
missing:
.org 0x231ed0 - 0x231dbc
invalid:
.org 0x231ed8 - 0x231dbc
getkey:
