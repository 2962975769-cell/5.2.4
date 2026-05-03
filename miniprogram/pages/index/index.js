const app = getApp()

Page({
  data: {
    summary: {
      totalAmount: '0.00',
      totalRecords: 0,
      impulsiveRate: 0
    },
    records: [],
    moodMap: {
      '开心': 'happy',
      '疲惫': 'tired',
      '焦虑': 'anxious',
      '无聊': 'bored',
      '兴奋': 'excited',
      '愤怒': 'angry',
      '平静': 'calm',
      '悲伤': 'sad',
      '其他': 'other'
    }
  },

  onLoad: function () {
    this.checkLogin()
  },

  onShow: function () {
    this.loadRecords()
    this.loadSummary()
  },

  onPullDownRefresh: function () {
    this.loadRecords()
    this.loadSummary()
    wx.stopPullDownRefresh()
  },

  checkLogin: function () {
    if (!app.globalData.userId) {
      wx.showModal({
        title: '温馨提示',
        content: '登录后即可使用完整功能',
        confirmText: '立即登录',
        success: (res) => {
          if (res.confirm) {
            this.doLogin()
          }
        }
      })
    }
  },

  doLogin: function () {
    app.login().then((res) => {
      app.showToast('登录成功', 'success')
      this.loadRecords()
      this.loadSummary()
    }).catch((err) => {
      console.error('登录失败', err)
      app.showToast('登录失败，请重试')
    })
  },

  loadRecords: function () {
    if (!app.globalData.userId) {
      this.setData({
        records: this.getMockRecords()
      })
      return
    }

    app.request({
      url: '/api/consumption/list',
      method: 'GET',
      success: (res) => {
        if (res.code === 200) {
          const records = res.data.slice(0, 10)
          this.setData({ records })
        } else {
          this.setData({
            records: this.getMockRecords()
          })
        }
      },
      fail: (err) => {
        console.error('加载记录失败', err)
        this.setData({
          records: this.getMockRecords()
        })
      }
    })
  },

  loadSummary: function () {
    const mockData = {
      totalAmount: '1256.80',
      totalRecords: 12,
      impulsiveRate: 0.25
    }
    this.setData({ summary: mockData })
  },

  getMockRecords: function () {
    return [
      {
        id: 1,
        amount: '128.50',
        category: '餐饮',
        isPlanned: true,
        mood: '开心',
        consumptionTime: '2024-01-15 12:30:00',
        predictionResult: '理性消费',
        predictionConfidence: 0.85
      },
      {
        id: 2,
        amount: '599.00',
        category: '购物',
        isPlanned: false,
        mood: '无聊',
        consumptionTime: '2024-01-14 19:45:00',
        predictionResult: '冲动消费',
        predictionConfidence: 0.78
      },
      {
        id: 3,
        amount: '45.00',
        category: '交通',
        isPlanned: true,
        mood: '平静',
        consumptionTime: '2024-01-14 08:20:00',
        predictionResult: '理性消费',
        predictionConfidence: 0.92
      },
      {
        id: 4,
        amount: '288.00',
        category: '娱乐',
        isPlanned: false,
        mood: '兴奋',
        consumptionTime: '2024-01-13 20:10:00',
        predictionResult: '冲动消费',
        predictionConfidence: 0.72
      }
    ]
  },

  viewRecord: function (e) {
    const id = e.currentTarget.dataset.id
    wx.showToast({
      title: '查看记录ID: ' + id,
      icon: 'none'
    })
  },

  goToRecord: function () {
    wx.switchTab({
      url: '/pages/record/record'
    })
  },

  formatTime: function (timeStr) {
    if (!timeStr) return ''
    const date = new Date(timeStr)
    const month = (date.getMonth() + 1).toString().padStart(2, '0')
    const day = date.getDate().toString().padStart(2, '0')
    const hour = date.getHours().toString().padStart(2, '0')
    const minute = date.getMinutes().toString().padStart(2, '0')
    return `${month}-${day} ${hour}:${minute}`
  }
})
