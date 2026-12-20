FirstworksEvents.barrelProcessStarting(event => {
  if (String(event.recipeId) === 'firstworks:mix_mortar') {
    event.barrel.getPersistentData().putBoolean('FirstworksScriptCancelled', true)
    event.cancel()
  }
  if (String(event.recipeId) === 'firstworks:test_barrel' &&
      String(event.recipeId.getNamespace()) === 'firstworks' && String(event.recipeId.getPath()) === 'test_barrel' &&
      event.getLevel() != null &&
      event.getPos() != null && event.getRecipe() != null && event.getInputFluid().getAmount() === 125 &&
      event.getOutputFluid().isEmpty())
    event.barrel.getPersistentData().putBoolean('FirstworksScriptStarted', true)
})

FirstworksEvents.barrelProcessCompleted(event => {
  if (String(event.recipeId) === 'firstworks:test_barrel' &&
      String(event.recipeId.getNamespace()) === 'firstworks' && String(event.recipeId.getPath()) === 'test_barrel' &&
      event.getLevel() != null &&
      event.getPos() != null && event.getRecipe() != null && event.getInputFluid().getAmount() === 125 &&
      event.getOutputFluid().isEmpty())
    event.barrel.getPersistentData().putBoolean('FirstworksScriptCompleted', true)
})
