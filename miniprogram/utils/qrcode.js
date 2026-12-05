/**
 * 零依赖标准 QR Code Version 1-L（21x21）矩阵生成器
 * 支持最多 17 字节 ASCII/核销码内容，手机微信/相机可直接扫码识别
 */

const GF_EXP = new Array(512)
const GF_LOG = new Array(256)
;(function initGalois() {
  let x = 1
  for (let i = 0; i < 255; i++) {
    GF_EXP[i] = x
    GF_LOG[x] = i
    x <<= 1
    if (x & 0x100) x ^= 0x11d
  }
  for (let i = 255; i < 512; i++) {
    GF_EXP[i] = GF_EXP[i - 255]
  }
})()

function gfMul(a, b) {
  if (a === 0 || b === 0) return 0
  return GF_EXP[GF_LOG[a] + GF_LOG[b]]
}

// Version 1-L: 19 data codewords + 7 EC codewords
function computeEcc7(data) {
  // Generator polynomial for 7 EC codewords: (x - a^0)...(x - a^6)
  let gen = [1]
  for (let i = 0; i < 7; i++) {
    const next = new Array(gen.length + 1).fill(0)
    const root = GF_EXP[i]
    for (let j = 0; j < gen.length; j++) {
      next[j] ^= gen[j]
      next[j + 1] ^= gfMul(gen[j], root)
    }
    gen = next
  }
  const msg = data.concat(new Array(7).fill(0))
  for (let i = 0; i < data.length; i++) {
    const coef = msg[i]
    if (coef !== 0) {
      for (let j = 1; j < gen.length; j++) {
        msg[i + j] ^= gfMul(gen[j], coef)
      }
    }
  }
  return msg.slice(data.length)
}

function encodeBytesV1L(text) {
  const bytes = []
  const str = String(text || '').slice(0, 17)
  for (let i = 0; i < str.length; i++) {
    bytes.push(str.charCodeAt(i) & 0xff)
  }
  const bits = []
  const pushBits = (val, len) => {
    for (let i = len - 1; i >= 0; i--) bits.push((val >> i) & 1)
  }
  pushBits(0b0100, 4) // Byte mode
  pushBits(bytes.length, 8)
  bytes.forEach(b => pushBits(b, 8))
  // Terminator up to 4 zero bits
  const maxBits = 19 * 8
  for (let i = 0; i < 4 && bits.length < maxBits; i++) bits.push(0)
  while (bits.length % 8 !== 0) bits.push(0)

  const data = []
  for (let i = 0; i < bits.length; i += 8) {
    let b = 0
    for (let j = 0; j < 8; j++) b = (b << 1) | bits[i + j]
    data.push(b)
  }
  const pads = [0xec, 0x11]
  let p = 0
  while (data.length < 19) {
    data.push(pads[p % 2])
    p++
  }
  const ecc = computeEcc7(data)
  return data.concat(ecc)
}

function createQrMatrix(text) {
  const N = 21
  const grid = Array.from({ length: N }, () => new Array(N).fill(null))
  const isFunc = Array.from({ length: N }, () => new Array(N).fill(false))

  const setFunc = (r, c, val) => {
    if (r >= 0 && r < N && c >= 0 && c < N) {
      grid[r][c] = val ? 1 : 0
      isFunc[r][c] = true
    }
  }

  // Finder patterns + separators
  const drawFinder = (sr, sc) => {
    for (let dr = -1; dr <= 7; dr++) {
      for (let dc = -1; dc <= 7; dc++) {
        const r = sr + dr, c = sc + dc
        if (r < 0 || r >= N || c < 0 || c >= N) continue
        const inside = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6
        const border = dr === 0 || dr === 6 || dc === 0 || dc === 6
        const center = dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4
        setFunc(r, c, inside && (border || center))
      }
    }
  }
  drawFinder(0, 0)
  drawFinder(0, N - 7)
  drawFinder(N - 7, 0)

  // Timing patterns
  for (let i = 8; i < N - 8; i++) {
    setFunc(6, i, i % 2 === 0)
    setFunc(i, 6, i % 2 === 0)
  }
  // Dark module
  setFunc(N - 8, 8, true)

  // Reserve format info bits (ECC Level L = 01, Mask 0 = 000 => format bits = 111011111000100)
  const formatBits = 0b111011111000100
  const fmtBit = (i) => (formatBits >> (14 - i)) & 1
  const coords1 = [
    [8, 0], [8, 1], [8, 2], [8, 3], [8, 4], [8, 5], [8, 7], [8, 8],
    [7, 8], [5, 8], [4, 8], [3, 8], [2, 8], [1, 8], [0, 8]
  ]
  const coords2 = [
    [20, 8], [19, 8], [18, 8], [17, 8], [16, 8], [15, 8], [14, 8],
    [8, 13], [8, 14], [8, 15], [8, 16], [8, 17], [8, 18], [8, 19], [8, 20]
  ]
  for (let i = 0; i < 15; i++) {
    setFunc(coords1[i][0], coords1[i][1], fmtBit(i) === 1)
    setFunc(coords2[i][0], coords2[i][1], fmtBit(i) === 1)
  }

  // Place data + ECC bits with Mask 0: (r + c) % 2 === 0
  const codewords = encodeBytesV1L(text)
  const allBits = []
  codewords.forEach(cw => {
    for (let b = 7; b >= 0; b--) allBits.push((cw >> b) & 1)
  })

  let bitIdx = 0
  let up = true
  for (let col = N - 1; col > 0; col -= 2) {
    if (col === 6) col--
    for (let i = 0; i < N; i++) {
      const row = up ? (N - 1 - i) : i
      for (let dc = 0; dc < 2; dc++) {
        const c = col - dc
        if (!isFunc[row][c]) {
          let bit = bitIdx < allBits.length ? allBits[bitIdx++] : 0
          if ((row + c) % 2 === 0) bit ^= 1 // Mask 0
          grid[row][c] = bit
        }
      }
    }
    up = !up
  }
  return grid
}

module.exports = { createQrMatrix }
