var firstworksRetted = false
events.listen('firstworks.barrelProcessCompleted', function (event) {
  if (String(event.getRecipeId()) === 'firstworks:ret_plant_fibre') firstworksRetted = true
})
events.listen('firstworks.barrelProcessStarting', function (event) {
  if (firstworksRetted && String(event.getRecipeId()) === 'firstworks:mix_mortar') event.cancel()
})
