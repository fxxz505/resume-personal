<script setup lang="ts">
import ToastContainer from '@/components/ToastContainer.vue'
import PwaUpdatePrompt from '@/components/PwaUpdatePrompt.vue'
</script>

<template>
  <router-view />
  <ToastContainer />
  <PwaUpdatePrompt />
</template>
