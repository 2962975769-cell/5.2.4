const app = getApp()

Page({
  data: {
    report: null,
    maxCategoryAmount: 0,
    totalCategoryAmount: 0,
    moodClassMap: {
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
    this.loadReport()
  },

  onShow: function () {
    this.loadReport()
  },

  onPullDownRefresh: function () {
    this.loadReport()
    wx.stopPullDownRefresh()
  },

  loadReport: function () {
    if (!app.globalData.userId) {
      this.loadMockReport()
      return
    }

    app.request({
      url: '/api/reports/weekly/latest',
      method: 'GET',
      success: (res) => {
        if (res.code === 200) {
          this.setReportData(res.data)
        } else {
          this.loadMockReport()
        }
      },
      fail: (err) => {
        console.error('加载报告失败', err)
        this.loadMockReport()
      }
    })
  },

  loadMockReport: function () {
    const mockReport = {
      id: 1,
      startDate: '2024-01-08',
      endDate: '2024-01-14',
      weekNumber: 2,
      totalAmount: '1256.80',
      totalRecords: 12,
      impulsiveCount: 3,
      impulsiveRate: 0.25,
      insights: '本周消费洞察：\n\n总消费金额：1256.80 元\n消费笔数：12 笔\n冲动消费比例：25.0%\n\n本周消费时最常见的心情是：开心\n本周消费最多的品类是：餐饮',
      suggestions: '本周您有一定比例的冲动消费，建议您：\n1. 注意观察自己在哪些情绪状态下更容易冲动消费\n2. 消费前多问自己几次：这是我真正需要的吗？',
      categoryStats: {
        categories: [
          { category: '餐饮', amount: '456.50', count: 5 },
          { category: '购物', amount: '399.00', count: 2 },
          { category: '娱乐', amount: '200.00', count: 2 },
          { category: '交通', amount: '120.30', count: 3 },
          { category: '其他', amount: '81.00', count: 0 }
        ]
      },
      moodStats: {
        moods: [
          { mood: '开心', count: 4, totalAmount: '520.00', avgAmount: '130.00' },
          { mood: '平静', count: 3, totalAmount: '180.00', avgAmount: '60.00' },
          { mood: '无聊', count: 2, totalAmount: '399.00', avgAmount: '199.50' },
          { mood: '疲惫', count: 2, totalAmount: '120.00', avgAmount: '60.00' },
          { mood: '兴奋', count: 1, totalAmount: '37.80', avgAmount: '37.80' }
        ]
      },
      moodSensitiveScenarios: {
        scenarios: [
          {
            mood: '无聊',
            totalRecords: 2,
            impulsiveCount: 2,
            impulsiveRate: 1.0,
            topCategory: '购物'
          },
          {
            mood: '兴奋',
            totalRecords: 1,
            impulsiveCount: 1,
            impulsiveRate: 1.0,
            topCategory: '娱乐'
          }
        ]
      }
    }
    
    this.setReportData(mockReport)
  },

  setReportData: function (report) {
    let maxCategoryAmount = 0
    let totalCategoryAmount = 0
    
    if (report.categoryStats && report.categoryStats.categories) {
      report.categoryStats.categories.forEach((item) => {
        const amount = parseFloat(item.amount)
        if (amount > maxCategoryAmount) {
          maxCategoryAmount = amount
        }
        totalCategoryAmount += amount
      })
    }
    
    this.setData({
      report: report,
      maxCategoryAmount: maxCategoryAmount,
      totalCategoryAmount: totalCategoryAmount
    })
  },

  generateReport: function () {
    if (!app.globalData.userId) {
      app.showToast('请先登录后再生成报告')
      return
    }

    wx.showLoading({ title: '生成报告中...' })
    
    app.request({
      url: '/api/reports/weekly/generate',
      method: 'POST',
      success: (res) => {
        wx.hideLoading()
        if (res.code === 200) {
          this.setReportData(res.data)
          app.showToast('报告生成成功', 'success')
        } else {
          app.showToast(res.message || '生成失败')
        }
      },
      fail: (err) => {
        wx.hideLoading()
        console.error('生成报告失败', err)
        app.showToast('生成报告失败，请稍后重试')
      }
    })
  }
})
