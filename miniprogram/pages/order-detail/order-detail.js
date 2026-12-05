const { request } = require('../../utils/request')
const { createQrMatrix } = require('../../utils/qrcode')

const STATUS_MAP = { 0: '待核销', 1: '已完成', 2: '已取消', 3: '已过期' }

Page({
  data: {
    orderId: null,
    order: null,
    spot: null,
    statusText: '',
    rating: 5,
    reviewContent: ''
  },

  onLoad(options) {
    this.setData({ orderId: options.id })
    this.loadDetail()
  },

  loadDetail() {
    request({ url: '/api/mp/bookings/' + this.data.orderId }).then((data) => {
      this.setData({
        order: data.order,
        spot: data.spot,
        statusText: STATUS_MAP[data.order.status] || '未知'
      }, () => {
        if (data.order && data.order.verifyCode) {
          this.drawQrCode(data.order.verifyCode)
        }
      })
    }).catch(() => {})
  },

  drawQrCode(codeText) {
    const query = wx.createSelectorQuery()
    query.select('#qrCanvas').fields({ node: true, size: true }).exec((res) => {
      if (!res || !res[0] || !res[0].node) return
      const canvas = res[0].node
      const ctx = canvas.getContext('2d')
      const winInfo = wx.getWindowInfo ? wx.getWindowInfo() : { pixelRatio: 2 }
      const dpr = winInfo.pixelRatio || 2
      const size = res[0].width || 150
      canvas.width = size * dpr
      canvas.height = size * dpr
      ctx.scale(dpr, dpr)

      const matrix = createQrMatrix(codeText)
      const modules = matrix.length
      const quiet = 2
      const cell = size / (modules + quiet * 2)

      ctx.fillStyle = '#ffffff'
      ctx.fillRect(0, 0, size, size)
      ctx.fillStyle = '#1b4332'
      for (let r = 0; r < modules; r++) {
        for (let c = 0; c < modules; c++) {
          if (matrix[r][c] === 1) {
            ctx.fillRect(
              Math.floor((c + quiet) * cell),
              Math.floor((r + quiet) * cell),
              Math.ceil(cell),
              Math.ceil(cell)
            )
          }
        }
      }
    })
  },

  cancelOrder() {
    wx.showModal({
      title: '确认取消预约？',
      content: '取消后名额将自动退回该时段。',
      success: (res) => {
        if (!res.confirm) return
        request({
          url: '/api/mp/bookings/' + this.data.orderId + '/cancel',
          method: 'POST',
          data: { reason: '游客取消预约' }
        }).then(() => {
          wx.showToast({ title: '已取消预约', icon: 'success' })
          this.loadDetail()
        }).catch(() => {})
      }
    })
  },

  setRating(e) {
    this.setData({ rating: Number(e.currentTarget.dataset.star) })
  },

  onReviewInput(e) {
    this.setData({ reviewContent: e.detail.value })
  },

  submitReview() {
    if (!this.data.reviewContent.trim()) {
      wx.showToast({ title: '请填写评价内容', icon: 'none' })
      return
    }
    request({
      url: '/api/mp/reviews',
      method: 'POST',
      data: {
        orderId: this.data.order.id,
        rating: this.data.rating,
        content: this.data.reviewContent.trim()
      }
    }).then(() => {
      wx.showToast({ title: '评价发布成功！', icon: 'success' })
      this.setData({ reviewContent: '' })
    }).catch(() => {})
  }
})
