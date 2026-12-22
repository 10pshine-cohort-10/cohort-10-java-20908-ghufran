import { api } from './client'

export const usersApi = {
  me: async () => (await api.get('/users/me')).data,

  // returns { token, user }: the old token stops working, so the new one must be saved
  changePassword: async (currentPassword, newPassword) =>
    (await api.put('/users/me/password', { currentPassword, newPassword })).data,
}
