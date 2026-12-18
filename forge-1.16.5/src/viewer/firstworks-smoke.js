var firstworksRetted = false
onEvent('firstworks.barrelProcessCompleted', function (event) {
  if (String(event.getRecipeId()) === 'firstworks:ret_plant_fibre') firstworksRetted = true
})
onEvent('firstworks.barrelProcessStarting', function (event) {
  if (firstworksRetted && String(event.getRecipeId()) === 'firstworks:mix_mortar') event.cancel()
})
