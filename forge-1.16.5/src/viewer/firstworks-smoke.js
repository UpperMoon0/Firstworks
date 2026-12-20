var firstworksRetted = false
onEvent('firstworks.barrelProcessCompleted', function (event) {
  if (String(event.getRecipeId()) === 'firstworks:ret_plant_fibre') {
    firstworksRetted = String(event.getRecipeId().getNamespace()) === 'firstworks' &&
      String(event.getRecipeId().getPath()) === 'ret_plant_fibre' &&
      event.getLevel() != null && event.getPos() != null && event.getRecipe() != null &&
      event.getInputFluid().getAmount() === 250
  }
})
onEvent('firstworks.barrelProcessStarting', function (event) {
  if (firstworksRetted && String(event.getRecipeId()) === 'firstworks:mix_mortar') event.cancel()
})
