"""Pure-Python class-file evidence reader; never loads or executes a Java class."""
from pathlib import Path
import hashlib
import json
import struct
import zipfile

ROOT = Path(__file__).resolve().parent
CACHE = Path('/workspace/scratch/f4c6675a8493/hunters-and-gates/addon/.runtime-libs')


class Reader:
    def __init__(self, data):
        self.data, self.at = data, 0

    def take(self, size):
        data = self.data[self.at:self.at + size]
        assert len(data) == size
        self.at += size
        return data

    def number(self, size):
        return int.from_bytes(self.take(size), 'big')


def parse(data):
    r = Reader(data)
    assert r.number(4) == 0xcafebabe
    minor, major, count = r.number(2), r.number(2), r.number(2)
    cp = [None] * count
    index = 1
    while index < count:
        tag = r.number(1)
        if tag == 1:
            cp[index] = (tag, r.take(r.number(2)).decode('utf-8', 'replace'))
        elif tag in (3, 4):
            cp[index] = (tag, r.take(4))
        elif tag in (5, 6):
            cp[index] = (tag, r.take(8))
            index += 1
        elif tag in (7, 8, 16, 19, 20):
            cp[index] = (tag, r.number(2))
        elif tag in (9, 10, 11, 12, 17, 18):
            cp[index] = (tag, r.number(2), r.number(2))
        elif tag == 15:
            cp[index] = (tag, r.number(1), r.number(2))
        else:
            raise ValueError(('constant-pool tag', tag))
        index += 1

    def symbol(index):
        value = cp[index]
        if value[0] == 1:
            return value[1]
        if value[0] in (7, 8, 16):
            return symbol(value[1])
        if value[0] == 12:
            return symbol(value[1]) + ':' + symbol(value[2])
        if value[0] in (9, 10, 11):
            return symbol(value[1]) + '.' + symbol(value[2])
        return repr(value)

    r.number(2)
    owner, superclass = symbol(r.number(2)), r.number(2)
    r.take(r.number(2) * 2)

    def attributes():
        result = {}
        for _ in range(r.number(2)):
            name = symbol(r.number(2))
            result[name] = r.take(r.number(4))
        return result

    for _ in range(r.number(2)):
        r.take(6)
        attributes()
    methods = {}
    for _ in range(r.number(2)):
        r.number(2)
        name, descriptor = symbol(r.number(2)), symbol(r.number(2))
        attrs = attributes()
        if 'Code' in attrs:
            code = Reader(attrs['Code'])
            code.take(4)
            methods[(name, descriptor)] = code.take(code.number(4))
    attributes()
    assert r.at == len(data)
    return owner, methods, symbol


def sha(data):
    return hashlib.sha256(data).hexdigest()
