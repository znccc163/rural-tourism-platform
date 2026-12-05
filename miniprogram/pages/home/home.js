const { request, resolveImg } = require('../../utils/request')

Page({
  data: {
    banners: [],
    notices: [],
    categories: [],
    recommendations: [],
    spots: [],
    activeCategoryId: null,
    keyword: ''
  },

  _lastRecTs: 0,

  onLoad() {
    this.loadHome()
  },

  onShow() {
    if (this._lastRecTs && Date.now() - this._lastRecTs > 30000) {
      this.loadRecommendations()
    }
  },

  onPullDownRefresh() {
    this.loadHome().finally(() => wx.stopPullDownRefresh())
  },

  loadHome() {
    wx.showNavigationBarLoading()
    return Promise.all([
      request({ url: '/api/mp/home' }),
      request({ url: '/api/mp/recommendations?limit=4', silentAuth: true }).catch(() => [])
    ]).then((pair) => {
      const homeData = pair[0] || {}
      const recList = pair[1] || []

      const banners = (homeData.banners || []).map(b => Object.assign({}, b, {
        fullImageUrl: resolveImg(b.imageUrl)
      }))
      const recommendations = recList.map(item => Object.assign({}, item, {
        spotId: item.spot.id,
        fullCoverImg: resolveImg(item.spot.coverImg)
      }))

      const hasFilter = this.data.activeCategoryId !== null || this.data.keyword.trim() !== ''
      const initialSpots = hasFilter
        ? this.data.spots
        : (homeData.hotSpots || []).map(s => Object.assign({}, s, {
            fullCoverImg: resolveImg(s.coverImg)
          }))

      this._lastRecTs = Date.now()
      this.setData({
        banners,
        notices: homeData.notices || [],
        categories: homeData.categories || [],
        recommendations,
        spots: initialSpots
      })

      if (hasFilter) {
        return this.loadSpots()
      }
    }).catch(() => {}).finally(() => {
      wx.hideNavigationBarLoading()
    })
  },

  loadRecommendations() {
    request({ url: '/api/mp/recommendations?limit=4', silentAuth: true }).then((recList) => {
      this._lastRecTs = Date.now()
      this.setData({
        recommendations: (recList || []).map(item => Object.assign({}, item, {
          spotId: item.spot.id,
          fullCoverImg: resolveImg(item.spot.coverImg)
        }))
      })
    }).catch(() => {})
  },

  loadSpots() {
    const params = []
    if (this.data.activeCategoryId) params.push('categoryId=' + this.data.activeCategoryId)
    if (this.data.keyword.trim()) params.push('keyword=' + encodeURIComponent(this.data.keyword.trim()))
    const query = params.length ? '?' + params.join('&') : ''
    return request({ url: '/api/mp/spots' + query }).then((pageData) => {
      const spots = (pageData.records || []).map(s => Object.assign({}, s, {
        fullCoverImg: resolveImg(s.coverImg)
      }))
      this.setData({ spots })
    }).catch(() => {})
  },

  onKeywordInput(e) {
    this.setData({ keyword: e.detail.value })
  },

  onSearch() {
    this.loadSpots()
  },

  selectCategory(e) {
    const id = e.currentTarget.dataset.id
    this.setData({ activeCategoryId: id === undefined ? null : id })
    this.loadSpots()
  },

  onBannerTap(e) {
    const spotId = e.currentTarget.dataset.spotId
    if (spotId) {
      wx.navigateTo({ url: '/pages/spot-detail/spot-detail?id=' + spotId })
    }
  },

  goMap() {
    wx.navigateTo({ url: '/pages/map/map' })
  },

  goDetail(e) {
    const id = e.currentTarget.dataset.id
    wx.navigateTo({ url: '/pages/spot-detail/spot-detail?id=' + id })
  }
})
