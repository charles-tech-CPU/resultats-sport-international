import { createRouter, createWebHistory } from 'vue-router'
import ResultsView from '../views/ResultsView.vue'

export default createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'results', component: ResultsView },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})
