import request from './request'

export const saveRecord      = data  => request.post('/health/record', data)
export const pushRecord      = data  => request.post('/health/push', data)
export const getRecords      = (limit = 20) => request.get('/health/records', { params: { limit } })
export const generateReport  = ()    => request.post('/health/report/generate')
export const getLatestReport = ()    => request.get('/health/report/latest')
export const getWeeklyChart  = ()    => request.get('/health/weekly-chart')