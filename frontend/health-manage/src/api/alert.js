import request from './request'

export const getAlerts    = ()  => request.get('/alert/list')
export const getUnread    = ()  => request.get('/alert/unread')
export const markAllRead  = ()  => request.post('/alert/read-all')