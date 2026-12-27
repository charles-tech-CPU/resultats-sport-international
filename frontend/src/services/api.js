import { api, data } from './http'

export { errorMessage } from './http'

// Lecture seule : les resultats sont ecrits par la veille sportive, avec son jeton
export default {
  getResults: params => api.get('/results', { params, paramsSerializer: { indexes: null } }).then(data),
  getSports: params => api.get('/sports', { params }).then(data),
  getCompetitions: sport => api.get('/competitions', { params: sport ? { sport } : {} }).then(data)
}
