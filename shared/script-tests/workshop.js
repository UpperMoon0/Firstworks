FirstworksEvents.barrelProcessStarting(event => {
  if (String(event.recipeId) === 'firstworks:mix_mortar') {
    event.barrel.getPersistentData().putBoolean('FirstworksScriptCancelled', true)
    event.cancel()
  }
  if (String(event.recipeId) === 'firstworks:test_barrel')
    event.barrel.getPersistentData().putBoolean('FirstworksScriptStarted', true)
})

FirstworksEvents.barrelProcessCompleted(event => {
  if (String(event.recipeId) === 'firstworks:test_barrel')
    event.barrel.getPersistentData().putBoolean('FirstworksScriptCompleted', true)
})
