# Fábrica Galáctica: guia completo

Mod de fábrica com tema de galáxia para **Minecraft 1.21.1 com NeoForge 21.1**. Você coleta poeira das estrelas e a processa em seis máquinas até forjar o Núcleo Galáctico, que vira um reator de 2.000 FE/t. Funciona em mundo solo e em servidor. A linha principal não depende de minérios, então também serve para skyblock.

No jogo em inglês, o nome é Galactic Factory. O id do mod é `fabrica_galactica`.

> Faça backup antes de instalar em um servidor.

[English / página inicial](../README.md)

## Gerar o .jar

**Mais simples no Windows:** dê dois cliques em `COMPILAR.bat`. Ele baixa o Java 21, compila e abre a pasta do `.jar`. Se der erro, a janela não fecha e o erro fica em `compilacao.txt`.

Com o JDK 21 e internet, abra o terminal na pasta do projeto:

```
gradlew.bat build
```

No Linux ou macOS, use `./gradlew build`. O arquivo sai em `build/libs/fabrica_galactica-1.21.1-<versão>.jar`.

## Instalar

O mod é **obrigatório no servidor e em cada cliente**, na mesma versão.

- **Cliente e mundo solo:** instale o NeoForge 21.1 para Minecraft 1.21.1 e coloque o `.jar` na pasta `mods` da instância.
- **Servidor:** pare o servidor, coloque o mesmo `.jar` na pasta `mods` e ligue de novo.

## Montar a linha

### O lado certo

Cada máquina entrega o produto no bloco **à direita de quem olha a frente dela**. Ao ser colocada, ela vira a frente para você. Então fique sempre do mesmo lado e coloque as máquinas da esquerda para a direita, encostadas.

Vista de frente:

```
                                             redstone    diamante   pérola + estrela
                                                |           |           |
  céu aberto                                 [funil]     [funil]     [funil]
      |                                         v           v           v
 +----------+----------+----------+----------+----------+----------+----------+------+
 | Coletor  |Triturador| Fornalha |  Prensa  | Montador | Montador |  Forja   | Baú  |
 | Cósmico  |   de     |   de     |  Gravi-  | Orbital  | Orbital  |de Singu- |      |
 |          | Meteoros |  Plasma  | tacional |(circuito)| (núcleo) | laridade |      |
 +----------+----------+----------+----------+----------+----------+----------+------+
  entrada  ------------------------- produto segue --------------------------> saída
```

Vista de cima, com os 10 painéis da montagem sugerida:

```
        P    P    P    P    P    P    P         <- 7 painéis atrás
   P    1    2*   3*   4    5v   6v   7v   B
                        você, olhando a frente das máquinas

   P = Painel Estelar        1 a 7 = máquinas na ordem acima
   * = painel em cima        v = funil em cima        B = baú
```

São 7 painéis atrás, 1 à esquerda do Coletor Cósmico, 1 em cima do Triturador de Meteoros e 1 em cima da Fornalha de Plasma. Deixe livre o espaço acima do Coletor.

### Passo a passo

Você precisa de 1 máquina de cada tipo, menos o Montador Orbital: são **2**. Algumas receitas de bancada usam material da própria linha, então ela cresce aos poucos.

1. Faça um Painel Estelar e um Coletor Cósmico. Coloque os dois a céu aberto e encostados. Um painel já sustenta o Coletor.
2. Junte 2 Poeiras Estelares Brutas e faça o Triturador de Meteoros. Ponha-o à direita do Coletor.
3. Com 2 Poeiras Estelares, faça a Fornalha de Plasma. Ponha-a à direita do Triturador.
4. Com 4 Poeiras Estelares, faça a Prensa Gravitacional. Ponha-a à direita da Fornalha.
5. Com 4 Placas Estelares para cada um, faça os dois Montadores Orbitais. Ponha-os em sequência à direita da Prensa.
6. O **primeiro** Montador recebe redstone e faz Circuitos de Nebulosa. O **segundo** recebe diamante e faz Núcleos Estelares.
7. Com 4 Placas Estelares, 2 Circuitos de Nebulosa e 1 Núcleo Estelar, faça a Forja de Singularidade. Ponha-a à direita do segundo Montador.
8. Abasteça a Forja com 8 Pérolas do Ender e 1 Estrela do Nether para cada Núcleo Galáctico.
9. Ponha um baú à direita da Forja e aumente os painéis até 10.

A linha reta não precisa de canos. Só os extras vêm de fora, à mão ou por um funil em cima de cada máquina. Use um funil separado por máquina.

### Energia

- Máquinas encostadas dividem energia. Um painel pode encostar em qualquer uma delas.
- Painéis **não** passam energia entre si: cada um precisa encostar em uma máquina ou em um cabo FE de outro mod.
- Cada máquina guarda até 50.000 FE.

| Gerador | Produção | Reserva | Condição |
|---|---|---|---|
| Painel Estelar | 40 FE/t de dia, 80 FE/t à noite | 20.000 FE | Céu aberto; chuva corta pela metade |
| Reator Galáctico | 2.000 FE/t | 1.000.000 FE | Nenhuma: sem combustível e sem céu |

**Quantos painéis:** 10 para a linha inteira em velocidade cheia, que gasta em média 412 FE/t. Se o servidor pula todas as noites, ponha 11. Com 5 painéis a linha funciona, mas rende menos da metade.

Esses números, e os de tempo abaixo, vêm de uma simulação da lógica do mod com céu limpo e extras sempre abastecidos. Não foram medidos no jogo.

### Cabos

O **Cabo Estelar** leva energia dos geradores até as máquinas e liga sozinho em tudo que usa FE. Receita: 6 lingotes de cobre, 2 redstones e 1 Poeira Estelar Bruta fazem 8 cabos. Uma rede leva até 10.000 FE/t (`cableTransfer` na configuração).

Também funcionam os cabos e canos do Mekanism e do Pipez, para energia e para itens. No Pipez, configure a ponta do gerador ou da máquina para extrair, com a chave dele.

### Câmara Estelar

Multibloco de 5x5x5, oco por dentro. Coloque o Controlador: ele fica no meio de uma das faces laterais, com a frente para fora. O holograma mostra os blocos de verdade, uma camada por vez, de baixo para cima: contorno ciano é Moldura Estelar (44, nas arestas), violeta é Vidro de Nebulosa (53, nos lados) e vermelho é bloco errado. Olhe para um deles para ver o nome. O Jade, no Controlador, lista o que falta.

| Fase | Massa | Energia |
|---|---|---|
| Protoestrela | 100 | 400 FE/t |
| Estrela amarela | 1.000 | 3.000 FE/t |
| Gigante vermelha | 4.000 | 8.000 FE/t |
| Buraco negro | 8.000 | nenhuma, solta 8 Matérias Escuras |

Combustível: Poeira Estelar Bruta (4 de massa), Poeira Estelar (10), Lingote Estelar (25), Brasa Solar (30) e Bloco de Metal Estelar (225). Coloque pela tela do Controlador, na mão ou por cano. A Matéria Escura sai na mesma tela. Lá também ficam os botões Alimentar e Trava, que para antes do colapso. Para não colapsar, corte o combustível: o comparador ajuda a automatizar.

### Reator de Estrela Anã

Multibloco de 15x15x15. Ponha um Piso do Reator no chão e o núcleo em cima dele, virado para você: o reator cresce atrás. Com os blocos na mochila, abra a tela e aperte **Montar**. À mão, siga o holograma, uma camada por vez.

| Bloco | Quantos |
|---|---|
| Anel do Reator | 104 |
| Piso do Reator | 164 |
| Pilar do Reator | 20 |
| Junta do Reator | 10 |
| Porta do Reator | 4 |
| Cristal de Contenção | 4 |
| Lâmpada Estelar | 4 |

Cabos, dutos e canos ligam nas quatro portas, e toda porta aceita tudo. Para acender ele precisa de combustível (o mesmo da Câmara Estelar) e de 5.000.000 FE.

- **Força** de 1 a 5: cada passo gasta 1 de massa por tick e, com calor de 75%, rende 30.000 FE/t.
- **Frio** de 0 a 5: gasta 2 mB por tick a cada passo. Com Nebulosa Líquida, deixe igual à força e o calor para em 75%. A água esfria a metade.
- Acima de **90%** de calor a estabilidade cai e o alarme toca. Em zero, a estrela explode.
- A **Segurança** vem ligada: segura a força em 3 e apaga a estrela com 88% de calor. Um sinal de redstone no núcleo também apaga, e o comparador lê o calor.

Na configuração: `reactorPower`, `reactorIgnition`, `reactorMeltdown` (desligue para a estrela não explodir) e `reactorBlast`.

### Níveis das máquinas

Toda máquina começa no nível I. Clique nela com o kit para subir: nada do que está dentro se perde, e recolhida ela mantém o nível.

| Nível | Como | Velocidade | Energia por item | Guarda |
|---|---|---|---|---|
| I | bancada | 1x | igual | 50.000 FE |
| II | Kit Estelar (Núcleo Estelar, 4 circuitos, 4 placas) | 2x | igual | 200.000 FE |
| III | Kit Galáctico (Núcleo Galáctico, 4 circuitos, 4 Ligas Cósmicas; rende 2) | 4x | 25% menos | 800.000 FE |

As velocidades mudam em `stellarSpeed` e `galacticSpeed`, na configuração do mundo.

### Cartões de melhoria

Vão nos dois slots da aba à direita da tela da máquina. Cada Cartão de Velocidade dá +50% de velocidade e +75% de gasto. Cada Cartão de Eficiência corta 20% do gasto. Até quatro de cada.

## Rede de armazenamento

1. Coloque um **Arquivo Estelar**, dê energia e ponha nele um **Cristal de Memória** (16 mil, 262 mil ou 4 milhões de itens, sem limite de tipos).
2. Ligue os aparelhos com **Cabo de Dados** ou encoste um no outro.
3. No **Terminal Estelar** dá para buscar, pegar e guardar itens. O **Terminal de Criação** tem também uma bancada que se reabastece da rede e aceita o **+** do JEI.
4. Encoste um **Tecelão Estelar** nas máquinas do mod: ele aprende as receitas delas sozinho. Para as de bancada, aperte **Ensinar** no Terminal de Criação, ou Ctrl e o **+** do JEI. Gasta um Padrão Vazio. O **Gravador de Padrões** continua servindo para desenhar à mão.
5. No terminal, clique no item, escolha a quantidade e mande fabricar, ou aperte **Manter** para a rede repor sozinha. A engrenagem mostra cada etapa. A rede aceita material parecido, como outra madeira.
6. Para usar baús e gavetas que você já tem, de qualquer mod, encoste neles um **Elo de Armazenamento** ligado na rede. Os itens continuam no lugar. Com controlador, encoste só nele.
7. **Prioridade:** no Arquivo e no Elo, o número maior guarda primeiro, e os itens saem do menor. No Tecelão, o maior trabalha primeiro e escolhe a receita quando existe mais de uma. Nos pedidos e no estoque, o botão da seta alterna entre normal, alta e baixa.
8. **Sem fio:** ponha uma **Antena Estelar** na rede (100 FE/t) e use o **Controle Estelar** em um terminal. Depois a tecla **Y** abre esse terminal de qualquer lugar, com o controle na mão, no inventário ou no Curios. Para ligar duas redes distantes, até de outra dimensão, use uma antena em cada, e uma **Estrela Entrelaçada** em cada antena: segure duas e use o botão direito para virarem um par. A antena mantém carregados os chunks da rede dela.
9. **Itens com dados (NBT):** qualquer item cabe. O terminal junta as versões do mesmo item (botão à direita liga e desliga), e a busca acha encantamento, poção e conteúdo de caixas. No Gravador, o botão **≈** faz um padrão que ignora os dados na entrada e na saída; itens com nome ou com algo dentro nunca são gastos por ele.

A rede gasta 20 FE/t por Arquivo e 2 FE/t por aparelho.

## O céu

- **Chuva de meteoros:** em 1 de cada 5 noites, em média, caem meteoritos perto dos jogadores, só em chão natural. Um operador pode chamar uma com `/galacticfactory meteorshower [segundos]`.
- **Geodo Estelar:** meteorito raro. Colocado na base, nascem Cristais Estelares nos lados livres. Colha no tamanho máximo.
- **Acelerador de Cristais:** encostado em Geodos e com energia (60 FE/t), faz crescer depressa e colhe.
- **Telescópio:** à noite, ligue as estrelas de uma constelação para ganhar um efeito por 10 minutos, uma vez por noite. Também mostra as chuvas das próximas sete noites.

- **Flor e Estufa Estelar:** a Semente Estelar cresce à noite, com o céu aberto, e dá poeira. A Estufa cultiva até 4 sementes sozinha.
- **Gerador de Gravidade Zero:** quem está no campo voa ou flutua. O raio vai de 4 a 20 blocos.
- **Elevador de Órbita:** com 100.000 FE, constrói uma plataforma no alto. Da altura 200 para cima o Coletor Estelar trabalha duas vezes mais rápido.

## Líquidos cósmicos

- **Condensador:** derrete itens em plasma ou nebulosa. Um datapack pode mudar a lista em `data/fabrica_galactica/data_maps/item/condensing.json`.
- **Gerador de Plasma:** queima 1 mB por tick e faz 300 FE/t.
- **Nebulosa:** cura quem entra nela e dobra a velocidade da Estufa e do Acelerador.
- **Tanque e Cano:** aceitam líquidos de qualquer mod.

## Missões

Abra o livro e clique na fita da esquerda, ou em Missões no sumário. Cada capítulo é uma constelação.

As recompensas ficam em `config/fabrica_galactica-quests.json`, criado na primeira vez que o mundo abre, com todas as missões. Mude `rewards` e `xp`:

```json
"fabrica_galactica:collector": {
  "name": "Pescar uma Estrela",
  "rewards": ["16 minecraft:diamond", "4 minecraft:emerald"],
  "xp": 50,
  "default": "16 minecraft:redstone, 16 minecraft:copper_ingot, 20 xp"
}
```

Até 8 recompensas por missão e 2304 de cada. `[]` tira todas. Vale item de qualquer mod. Use `/reload` ou abra o mundo de novo. `default` mostra a recompensa original: para desfazer, copie de volta ou apague a missão inteira. Se um item estiver escrito errado, aquela missão mantém a recompensa original e o log diz qual foi. Em um servidor, só o arquivo do servidor conta.

Um datapack pode criar missões em `data/<nome>/fabrica_galactica/quest/<id>.json` e capítulos em `quest_chapter`:

```json
{
  "chapter": "fabrica_galactica:sky", "icon": "minecraft:diamond", "x": 5.0, "y": 5.0,
  "requires": ["fabrica_galactica:core"],
  "tasks": [{ "item": { "item": "minecraft:diamond" }, "count": 8 }, { "action": "ride_elevator" }],
  "rewards": [{ "id": "minecraft:emerald", "count": 4 }], "xp": 50
}
```

O título e o texto vêm do arquivo de idioma: `quest.<nome>.<id>` e `quest.<nome>.<id>.text`.

## Cadeia de produção

20 ticks são 1 segundo. Valores com a configuração padrão.

| Máquina | Entra | Sai | Tempo | Energia |
|---|---|---|---|---|
| Coletor Cósmico | só energia e céu aberto | 1 Poeira Estelar Bruta | 100 ticks (5 s) | 20 FE/t |
| Triturador de Meteoros | 1 Poeira Estelar Bruta | 2 Poeira Estelar | 80 ticks (4 s) | 30 FE/t |
| Fornalha de Plasma | 2 Poeira Estelar | 1 Lingote Estelar | 100 ticks (5 s) | 40 FE/t |
| Prensa Gravitacional | 1 Lingote Estelar | 1 Placa Estelar | 80 ticks (4 s) | 40 FE/t |
| Montador Orbital | 2 Placa Estelar + 2 redstone | 1 Circuito de Nebulosa | 160 ticks (8 s) | 60 FE/t |
| Montador Orbital | 4 Circuito de Nebulosa + 1 diamante | 1 Núcleo Estelar | 800 ticks (40 s) | 60 FE/t |
| Forja de Singularidade | 8 Núcleo Estelar + 8 Pérola do Ender + 1 Estrela do Nether | 1 Núcleo Galáctico | 6.000 ticks (5 min) | 200 FE/t |

**Para 1 Núcleo Galáctico:** 64 Poeiras Estelares Brutas, 64 redstone, 8 diamantes, 8 Pérolas do Ender, 1 Estrela do Nether e cerca de 2,6 milhões de FE.

**Ritmo na simulação:** o primeiro sai em cerca de 11,4 minutos com a linha pronta; depois, um a cada 5,4 minutos.

## Receitas de bancada

Cada receita faz 1 bloco e usa os nove espaços da bancada.

**Painel Estelar**
```
V V V    V = vidro
C R C    C = lingote de cobre    R = redstone
F F F    F = lingote de ferro
```

**Coletor Cósmico**
```
V P V    V = vidro               P = para-raios
F H F    F = lingote de ferro    H = funil
F R F    R = redstone
```

**Triturador de Meteoros**
```
F P F    F = lingote de ferro         P = pistão
B S B    B = Poeira Estelar Bruta     S = sílex
F R F    R = redstone
```

**Fornalha de Plasma**
```
F A F    F = lingote de ferro    A = alto-forno
E R E    E = Poeira Estelar      R = redstone
F F F
```

**Prensa Gravitacional**
```
F B F    F = lingote de ferro    B = bloco de ferro
E P E    E = Poeira Estelar      P = pistão
E R E    R = redstone
```

**Montador Orbital**
```
P R P    P = Placa Estelar       R = redstone
F C F    F = lingote de ferro    C = minecraft:crafter (o bloco que fabrica com redstone)
P R P
```

**Forja de Singularidade**
```
P C P    P = Placa Estelar       C = Circuito de Nebulosa
O N O    O = obsidiana           N = Núcleo Estelar
P C P
```

**Reator Galáctico**
```
P C P    P = Placa Estelar       C = Circuito de Nebulosa
N G N    N = Núcleo Estelar      G = Núcleo Galáctico
P C P
```

Para recolher os blocos, use picareta de ferro ou melhor. A máquina quebrada solta os itens que tinha dentro, mas perde a energia guardada.

## Idioma

O mod aparece em português quando o jogo está em português, e em inglês em qualquer outro idioma.

Para trocar só o idioma do mod, clique na **engrenagem** no canto superior direito da tela de uma máquina. Cada clique passa por Automático, English e Português. A mesma opção fica em **Mods > Fábrica Galáctica > Config**. A escolha é de cada jogador. Depois de trocar, a busca do inventário criativo só acha os nomes no novo idioma após apertar F3+T.

## Configuração do servidor

Arquivo `config/fabrica_galactica-server.toml`, criado na primeira vez que o mundo abre. Para mudar só um mundo, coloque uma cópia na pasta `serverconfig` dele. Os valores valem para todos os jogadores. Pare o servidor antes de editar.

| Opção | Padrão | Limites | O que faz |
|---|---|---|---|
| `machineSpeed` | 1.0 | 0.1 a 20.0 | Velocidade; 2.0 é duas vezes mais rápido |
| `machineEnergyCost` | 1.0 | 0.0 a 100.0 | Multiplica o gasto por tick; 0 deixa de graça |
| `solarDay` | 40 | 0 a 100000 | FE/t do Painel Estelar de dia |
| `solarNight` | 80 | 0 a 100000 | FE/t do Painel Estelar à noite |
| `reactor` | 2000 | 0 a 1000000 | FE/t do Reator Galáctico |

`machineSpeed` não muda o gasto por tick. Com 2.0, cada item sai na metade do tempo e gasta metade da energia.

### Minérios

Parte `[ores]` do mesmo arquivo: quantos veios nascem em cada chunk. Com 0, o minério não aparece. Só muda chunks que ainda não foram criados.

| Opção | Padrão | Minério | Onde |
|---|---|---|---|
| `stardustOreVeins` | 7 | Poeira Estelar | Mundo normal, abaixo da altura 56 |
| `solarOreVeins` | 8 | Solar | Nether, qualquer altura |
| `voidOreVeins` | 7 | Vazio | End, dentro das ilhas |

Tamanho do veio e altura ficam em `data/fabrica_galactica/worldgen/`, para um datapack. Em mapas de ilha no vazio, a Brasa Solar e o Fragmento do Vazio também vêm nos meteoritos.

### Guardião Estelar

Fica no mesmo arquivo, na parte `[guardian]`. No jogo: **Mods > Fábrica Galáctica > Config**. O dano é em meios corações, na dificuldade Normal; Fácil diminui e Difícil aumenta, como em qualquer monstro.

| Opção | Padrão | O que faz |
|---|---|---|
| `guardianEnabled` | true | Com false, acender os pedestais já libera o prêmio |
| `guardianHealth` | 300 | Vida, até 1000000 |
| `guardianHealthPerPlayer` | 120 | Vida extra para cada outro jogador por perto, até 5 |
| `guardianArmor` | 10 | Armadura, até 30 |
| `guardianPunchDamage` | 14 | Dano do soco |
| `guardianShardDamage` | 8 | Dano de cada estilhaço de cristal |
| `guardianRayDamage` | 5 | Dano do raio a cada meio segundo; ignora armadura |
| `guardianStarDamage` | 9 | Dano de cada estrela cadente; ignora armadura |
| `guardianPulseDamage` | 12 | Dano do pulso ao lado dele, metade na borda; ignora armadura |
| `guardianSpeed` | 1.0 | Velocidade de voo |
| `guardianPause` | 1.0 | Descanso entre os golpes; 0.5 ataca mais vezes |
| `guardianRageAt` | 0.5 | Parte da vida em que fica com raiva; 0 nunca |
| `guardianHeals` | true | Se cura depois de 10 segundos sem luta |
| `guardianExperience` | 200 | Experiência que solta |

Vida e armadura valem para os Guardiões que acordarem depois da mudança. O resto vale na hora. Os prêmios são tabelas de saque, que um datapack troca: `data/fabrica_galactica/loot_table/chests/observatory/heart.json` (presente da singularidade) e `loot_table/entities/star_guardian.json` (o que ele solta).

## Mudar receitas

As receitas das máquinas são JSON em `data/fabrica_galactica/recipe/processing/`: `raw_stardust`, `stardust`, `stellar_ingot`, `stellar_plate`, `nebula_circuit`, `stellar_core` e `galactic_core`. As de bancada ficam uma pasta acima, com o nome do bloco.

Regras do formato:

- `machine`: `star_collector`, `meteor_crusher`, `plasma_furnace`, `gravity_press`, `orbital_assembler` ou `singularity_forge`.
- `ingredients`: a **ordem é o slot**. O Coletor não tem slot; Triturador, Fornalha e Prensa têm 1; Montador e Forja têm 3. Cada um aceita `item` ou `tag`, com `count`.
- `time`: em ticks, maior que zero.
- `energy_per_tick`: em FE, zero ou mais.
- Em uma mesma máquina, não crie duas receitas que aceitem os mesmos itens nos mesmos slots: só uma delas vai rodar.

### Por datapack

Um arquivo com o mesmo caminho substitui o do mod. Exemplo que corta o tempo da Forja pela metade:

```
world/datapacks/minha_fabrica/
  pack.mcmeta
  data/fabrica_galactica/recipe/processing/galactic_core.json
```

`pack.mcmeta`:
```json
{"pack": {"pack_format": 48, "description": "Ajustes da Fábrica Galáctica"}}
```

`galactic_core.json`:
```json
{
  "type": "fabrica_galactica:singularity_forge",
  "ingredients": [
    {"item": "fabrica_galactica:stellar_core", "count": 8},
    {"item": "minecraft:ender_pearl", "count": 8},
    {"item": "minecraft:nether_star", "count": 1}
  ],
  "result": {"id": "fabrica_galactica:galactic_core", "count": 1},
  "time": 3000,
  "energy_per_tick": 200
}
```

Rode `/reload` depois de salvar.

### Por KubeJS

O KubeJS é opcional: o mod funciona sem ele. Testado com o KubeJS 2101.7.2, que exige o JEI 19.25.0.32 ou mais novo no cliente.

Cada máquina tem uma função. Tempo e energia são opcionais:

```js
ServerEvents.recipes(event => {
  const fabrica = event.recipes.fabrica_galactica

  fabrica.meteor_crusher('3x minecraft:diamond', 'minecraft:coal_block').time(200).energy(50)
  fabrica.orbital_assembler('minecraft:beacon', ['minecraft:nether_star', '3x minecraft:obsidian']).time('30s')

  event.remove({ id: 'fabrica_galactica:processing/galactic_core' })
})
```

As funções são `star_collector`, `meteor_crusher`, `plasma_furnace`, `gravity_press`, `orbital_assembler` e `singularity_forge`. O arquivo `exemplo-kubejs.js` mostra mais casos.

### Combustível da estrela

Em `kubejs/data/fabrica_galactica/data_maps/item/star_fuel.json`, ou no mesmo caminho em um datapack. O número é a massa que cada item dá:

```json
{
  "values": { "minecraft:nether_star": 500 },
  "remove": ["fabrica_galactica:raw_stardust"]
}
```

## Problemas comuns

| O que aparece | Causa | O que fazer |
|---|---|---|
| Montador em **Falta material ou item errado**, com itens dentro | Um cano sem filtro misturou os extras: redstone no Montador de núcleos ou diamante no de circuitos | Tire o item errado à mão. Use filtro no cano ou um funil por máquina |
| **Precisa ver o céu** | Há algo tapando o céu acima do Coletor | Libere a coluna acima dele. As outras máquinas podem ficar cobertas |
| Painel mostra 0 FE/t | Céu tapado acima do painel | Clique nele com o botão direito para ver a produção e libere o céu |
| **Sem energia** | Poucos painéis, chuva, ou painel encostado só em outro painel | Encoste cada painel em uma máquina e aumente até 10. O progresso não se perde |
| **Saída cheia** | O bloco à direita está cheio, falta ou não aceita o produto | Confira a ordem e o lado da máquina |
| O produto não passa adiante | Máquina virada para o outro lado | Quebre e coloque de novo, ficando do mesmo lado das outras |
| A Forja não começa | Falta algum dos três ingredientes na quantidade certa | Confira 8 Núcleos Estelares, 8 Pérolas do Ender e 1 Estrela do Nether |
| Receitas das máquinas não aparecem no JEI | JEI ausente ou antigo | Use o JEI 19.21 ou mais novo para 1.21.1 |
| Não dá para entrar no servidor | Mod ausente ou em versão diferente em um dos lados | Use o mesmo `.jar` nos dois |

**A energia some para uma máquina vizinha.** Máquinas encostadas sempre dividem energia, mesmo de donos diferentes. Num servidor, deixe um bloco de distância na divisa do terreno.

## Licença

[MIT](../LICENSE). Pode baixar, modificar e publicar a sua versão, desde que o aviso com o nome do autor, KING_SLEIDER, continue junto.
