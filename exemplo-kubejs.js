// Galactic Factory + KubeJS (1.21.1)
// Coloque em kubejs/server_scripts/ e rode /reload no jogo.

ServerEvents.recipes(event => {
  const fabrica = event.recipes.fabrica_galactica

  // Uma função por máquina: resultado, ingrediente. Tempo e energia são opcionais (100 ticks e 30 FE por tick).
  fabrica.meteor_crusher('3x minecraft:diamond', 'minecraft:coal_block').time(200).energy(50)
  fabrica.plasma_furnace('minecraft:glass', '4x #minecraft:sand')
  fabrica.gravity_press('minecraft:diamond', '64x minecraft:coal')

  // Montador e Forja aceitam até 3 ingredientes, na ordem dos slots.
  fabrica.orbital_assembler('minecraft:beacon', ['minecraft:nether_star', '3x minecraft:obsidian', '5x minecraft:glass']).time('30s')
  fabrica.singularity_forge('minecraft:elytra', ['8x minecraft:phantom_membrane', 'fabrica_galactica:dark_matter']).time(6000).energy(200)

  // Trocar uma receita do mod: remova pelo id e escreva a nova.
  event.remove({ id: 'fabrica_galactica:processing/galactic_core' })
  fabrica.singularity_forge('fabrica_galactica:galactic_core',
    ['4x fabrica_galactica:stellar_core', '8x minecraft:ender_pearl', 'minecraft:nether_star']).time(3000).energy(200)

  // O Coletor não tem ingrediente. Para mudar o que ele junta, tire a receita antiga primeiro.
  // event.remove({ type: 'fabrica_galactica:star_collector' })
  // fabrica.star_collector('2x fabrica_galactica:raw_stardust').time(60).energy(20)

  // Também funciona: tirar tudo de uma máquina, ou trocar um ingrediente em todas as receitas.
  // event.remove({ type: 'fabrica_galactica:gravity_press' })
  // event.replaceInput({ mod: 'fabrica_galactica' }, 'minecraft:nether_star', 'minecraft:diamond_block')
})
