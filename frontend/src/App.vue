<template>
  <nav class="topbar">
    <a :href="PORTAL_URL" class="portal-link" title="Retour au portail du foyer">← Portail</a>
    <span class="brand">🏅 Résultats sport international</span>
  </nav>
  <main><router-view /></main>
</template>

<script setup>
import { PORTAL_URL } from './portal'
</script>
