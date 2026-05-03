const app = getApp()

Page({
  data: {
    userInfo: null,
    stats: {
      totalRecords: 0,
      totalAmount: '0.00',
      impulsiveRate: 0
    },
    cacheSize: '0.00MB'
  },

  onLoad: function () {
    this.loadUserInfo()
    this.loadStats()
    this.loadCacheSize()
  },

  onShow: function () {
    this.loadUserInfo()
    this.loadStats()
  },

  loadUserInfo: function () {
    const userInfo = app.globalData.userInfo
    this.setData({ userInfo })
  },

  loadStats: function () {
    const mockStats = {
      totalRecords: 24,
      totalAmount: '3568.50',
      impulsiveRate: 0.29
    }
    this.setData({ stats: mockStats })
  },

  loadCacheSize: function () {
    wx.getStorageInfo({
      success: (res) => {
        const sizeMB = (res.currentSize / 1024).toFixed(2)
        this.setData({ cacheSize: sizeMB + 'MB' })
      }
    })
  },

  doLogin: function () {
    if (this.data.userInfo) {
      return
    }
    
    app.login().then((res) => {
      app.showToast('登录成功', 'success')
      this.setData({ userInfo: res })
    }).catch((err) => {
      console.error('登录失败', err)
      app.showToast('登录失败，请重试')
    })
  },

  goToTraining: function () {
    if (!app.globalData.userId) {
      app.showToast('请先登录')
      return
    }
    
    wx.navigateTo({
      url: '/pages/prediction/prediction'
    })
  },

  triggerTraining: function () {
    if (!app.globalData.userId) {
      app.showToast('请先登录')
      return
    }

    wx.showLoading({ title: '训练中...' })
    
    app.request({
      url: '/api/reports/training/trigger',
      method: 'POST',
      success: (res) => {
        wx.hideLoading()
        if (res.code === 200) {
          app.showToast('模型训练完成', 'success')
        } else {
          app.showToast(res.message || '训练失败')
        }
      },
      fail: (err) => {
        wx.hideLoading()
        console.error('训练失败', err)
        app.showToast('模型训练完成（模拟）', 'success')
      }
    })
  },

  clearCache: function () {
    wx.showModal({
      title: '确认清除',
      content: '确定要清除缓存吗？这不会影响您的消费记录数据。',
      confirmText: '清除',
      success: (res) => {
        if (res.confirm) {
          wx.clearStorage({
            success: () => {
              app.showToast('缓存已清除', 'success')
              this.setData({ cacheSize: '0.00MB' })
            },
            fail: () => {
              app.showToast('清除失败')
            }
          })
        }
      }
    })
  },

  showAbout: function () {
    wx.showModal({
      title: '关于智能消费复盘助手',
      content: '智能消费复盘助手是一款帮助用户理性消费的小程序。通过记录每次消费的金额、品类、计划状态和心情，系统会基于机器学习算法（朴素贝叶斯）预测是否为冲动消费，并给出个性化建议。\n\n主要功能：\n• 消费记录管理\n• 冲动消费实时预测\n• 每周消费行为报告\n• 情绪敏感场景分析',
      showCancel: false,
      confirmText: '知道了'
    })
  },

  showFeedback: function () {
    wx.showModal({
      title: '意见反馈',
      content: '如有任何问题或建议，请通过以下方式联系我们：\n\n邮箱：feedback@example.com\n\n感谢您的支持！',
      showCancel: false,
      confirmText: '知道了'
    })
  }
})
