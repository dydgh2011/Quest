"""Minimal PNG read/write (no Pillow). Supports color type 3 (1/2/4/8-bit palette + tRNS) and 6 (8-bit RGBA), 2 (8-bit RGB)."""
import struct, zlib


def read(path):
    data = open(path, 'rb').read()
    pos = 8
    idat = b''
    plte = None
    trns = None
    while pos < len(data):
        ln, typ = struct.unpack('>I4s', data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + ln]
        pos += 12 + ln
        if typ == b'IHDR':
            w, h, bd, ct, _, _, il = struct.unpack('>IIBBBBB', body)
        elif typ == b'PLTE':
            plte = [tuple(body[i:i + 3]) for i in range(0, len(body), 3)]
        elif typ == b'tRNS':
            trns = list(body)
        elif typ == b'IDAT':
            idat += body
    assert il == 0
    raw = zlib.decompress(idat)
    ch = {3: 1, 6: 4, 2: 3}[ct]
    bpp_bits = ch * bd
    stride = (w * bpp_bits + 7) // 8
    bpp = max(1, bpp_bits // 8)
    rows = []
    prev = bytearray(stride)
    i = 0
    for _ in range(h):
        f = raw[i]; i += 1
        line = bytearray(raw[i:i + stride]); i += stride
        for x in range(stride):
            a = line[x - bpp] if x >= bpp else 0
            b = prev[x]
            c = prev[x - bpp] if x >= bpp else 0
            if f == 1: line[x] = (line[x] + a) & 255
            elif f == 2: line[x] = (line[x] + b) & 255
            elif f == 3: line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                p = a + b - c; pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pr = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                line[x] = (line[x] + pr) & 255
        rows.append(line); prev = line
    px = []
    for line in rows:
        row = []
        if ct == 3:
            per = 8 // bd if bd < 8 else 1
            for x in range(w):
                if bd < 8:
                    byte = line[x // per]
                    shift = 8 - bd * (x % per + 1)
                    idx = (byte >> shift) & ((1 << bd) - 1)
                else:
                    idx = line[x]
                r, g, b = plte[idx]
                a = trns[idx] if trns and idx < len(trns) else 255
                row.append((r, g, b, a))
        elif ct == 6:
            row = [tuple(line[x * 4:x * 4 + 4]) for x in range(w)]
        else:
            row = [tuple(line[x * 3:x * 3 + 3]) + (255,) for x in range(w)]
        px.append(row)
    return w, h, px


def write(path, w, h, px):
    raw = b''.join(b'\x00' + bytes(v for p in row for v in p) for row in px)
    def chunk(t, b):
        return struct.pack('>I', len(b)) + t + b + struct.pack('>I', zlib.crc32(t + b) & 0xffffffff)
    with open(path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n')
        f.write(chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)))
        f.write(chunk(b'IDAT', zlib.compress(raw, 9)))
        f.write(chunk(b'IEND', b''))
