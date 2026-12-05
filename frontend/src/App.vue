<template>
  <!-- 根组件：仅承载路由视图 -->
  <router-view />
</template>

<script setup>
// App 根组件，页面内容全部由路由渲染
</script>

<style>
/* 全局基础样式 */
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}
body {
  font-family: 'Helvetica Neue', Helvetica, 'PingFang SC', 'Microsoft YaHei', Arial, sans-serif;
  background-color: #f5f7fa;
  color: #303133;
}
a {
  text-decoration: none;
  color: inherit;
}
</style>
