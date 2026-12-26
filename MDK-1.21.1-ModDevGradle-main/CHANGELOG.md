# Natural Disasters: Supercell — 1.5.0

## ✨ New

### 🎛️ Disaster Machine
- A new block that summons the disaster you choose:
  - pick the disaster, its intensity, its variant (for tornadoes) and how far away it happens;
  - craft it from iron blocks, glass, a redstone block, a Weather Radar and a diamond.
- Each disaster arrives the way it would in nature:
  - **Tornado:** a wall cloud forms and an alert goes out, then the tornado warning, then the tornado touches down.
  - **Tsunami:** a tsunami warning, then the wave arrives a while later.
  - **Hurricane:** a warning, then it comes in from the nearest ocean within 1500 blocks.
  - **Volcano:** a warning, then the eruption. It needs a volcano within 500 blocks.
  - **Rain and storms:** they come in from far away.
  - **Other disasters:** happen at the intensity and distance you set.
- Config: `machine.opsOnly` (only operators can use it) and `machine.cooldown` (seconds between uses).

### 🌪️ Tornado touchdown
- Tornadoes now form gradually:
  - the condensation funnel lowers out of the wall cloud while the debris whirl rises from the ground;
  - when they meet, the tornado is fully formed.
- Tornadoes summoned with `/disasters tornado` go through the same sequence: wall cloud, warning, then touchdown.

## 🛠️ Fixes and balance (from community feedback)
- **Shelters protect what is inside.**
  - Tornadoes no longer lift or hurt mobs and players inside closed rooms or caves.
  - A mob or player is sheltered when there is a roof over it and walls between it and the vortex.
  - The wind only gets in once the tornado tears the building open, so reinforced buildings keep farms and animals safe even in an EF5.
  - The roof is checked block by block, so a room you have just closed up protects you right away.
  - A tornado passing right over a building no longer reaches the mobs inside it.
- **Earthquake camera shake scales with magnitude.**
  - Small quakes are now a light tremor (about 6% of the old shaking at M4).
  - Only great quakes (M7 and up) shake hard.
- **Hurricane winds push players.**
  - Out in the open, and under trees, the wind now drags you along.
  - Category 4–5 eyewall winds make it nearly impossible to walk against them.
  - The push respects the `affectPlayers` setting, and you are safe indoors.
- **Fewer supercells.**
  - Unstable air now mostly builds ordinary thunderstorms; only about a third of convective storms become supercells.
  - If you want more tornadoes, raise `stormFrequency`.

## 🧩 Fabric and 1.20.1
- The mod now also runs on **Forge 1.20.1** and on **Fabric** (1.20.1, 1.21.1 and 26.3).
- On Fabric it needs **Fabric API** and **Forge Config API Port**.

---

# Natural Disasters: Supercell — 1.4.0

## ✨ New

### 🎮 Now also for Minecraft 26.3
- The mod is available for **Minecraft 1.21.1** and **Minecraft 26.3** (NeoForge, Java 25), with the same features in both.

### 🌩️ Rebuilt Ultra preset
- **3D clouds:**
  - nearby clouds are real 3D volumes, with a sunlit side, a bright top, a flat dark base and soft edges;
  - distant clouds stay as light cards, so performance holds up;
  - supercell mesocyclones are stacked 3D plates (the "mothership" look).
- **Golden hour:** at sunrise and sunset, clouds and tornadoes turn warm orange.
- **Realistic tornadoes:**
  - a smooth, opaque condensation funnel with a high-definition texture;
  - striations that spiral with the rotation, and subtle ripples running up the funnel;
  - the funnel is a dark silhouette against the sun and pale when the sun is behind you;
  - more detailed funnel mesh.
- **Storms:**
  - lightning flickers inside the clouds;
  - mammatus pouches under the anvil;
  - the sky darkens, with a greenish tint, under supercells.
- **Aerial perspective:** distant clouds and tornadoes fade into a pale, bluish haze.
- **Tsunamis:** deep teal water, a lip that curls over the face of the wave, and white spray blown off the crest.
- **Preset values:** particles 200%, dust cloud 160%, cloud distance 1536 blocks.

### ❄️ Cold fronts
- A long cold front sweeps across the world, bringing:
  - a squall line of thunderstorms with a tiered **shelf cloud** (supercells and tornadoes are possible);
  - then a band of rain, a wind shift and a temperature drop of up to 11 °C;
  - then cooler, drier air and clearing skies.
- A chat alert warns you when one is approaching; on the radar it is a blue line with triangles.
- Cold fronts form on their own about every 1.5 hours, and can be turned off in the **Realism** tab.
- **`/disasters coldfront [distance] [strength%]`**.

### 🏠 Floods get into houses
- Flood water now gets into buildings through doors, trapdoors, fence gates and fences, fills the rooms to the level outside and runs down into basements.
- Walls stop the water, and so do **sandbags in the doorway** and the **Storm Shelter Door**.
- The water inside drains away when the flood goes down.
- Flood water is now muddy brown-green, like real floodwater.

## 🛠️ Fixes
- In Ultra, the mesocyclone no longer looks like a solid dark disc when seen from below.
- In Ultra, the lowering under thin tornadoes is no longer an oversized grey ball.
- Cloud textures are smoothly filtered instead of pixelated.

---

# Natural Disasters: Supercell — 1.4.0 (Português)

## ✨ Novidades

### 🎮 Agora também para Minecraft 26.3
- O mod está disponível para **Minecraft 1.21.1** e **Minecraft 26.3** (NeoForge, Java 25), com os mesmos recursos nas duas versões.

### 🌩️ Predefinição Ultra refeita
- **Nuvens 3D:**
  - as nuvens próximas são volumes 3D de verdade, com o lado iluminado pelo sol, topo claro, base achatada e escura e bordas suaves;
  - as nuvens distantes continuam como cartões leves, para não pesar;
  - a mesociclone das supercélulas é feita de discos 3D empilhados (o visual de "nave-mãe").
- **Hora dourada:** no nascer e no pôr do sol, as nuvens e os tornados ficam com tom alaranjado.
- **Tornados realistas:**
  - funil de condensação liso e opaco, com textura em alta definição;
  - estrias que se enrolam em espiral no sentido da rotação, e ondulações sutis subindo pelo funil;
  - o funil fica escuro contra o sol e claro quando o sol está atrás de você;
  - malha do funil mais detalhada.
- **Tempestades:**
  - relâmpagos piscando dentro das nuvens;
  - mammatus sob a bigorna;
  - o céu escurece, com tom esverdeado, sob as supercélulas.
- **Perspectiva atmosférica:** nuvens e tornados distantes se fundem numa névoa clara e azulada.
- **Tsunamis:** água verde-azulada funda, crista que se enrola sobre a frente da onda e borrifo branco soprado da crista.
- **Valores da predefinição:** partículas 200%, nuvem de poeira 160%, distância das nuvens 1536 blocos.

### ❄️ Frentes frias
- Uma longa frente fria atravessa o mundo e traz:
  - uma linha de tempestades com **nuvem-prateleira** em degraus (supercélulas e tornados são possíveis);
  - depois uma faixa de chuva, mudança no vento e queda de até 11 °C na temperatura;
  - depois ar mais frio e seco, e céu limpo.
- Um alerta no chat avisa quando uma se aproxima; no radar ela aparece como uma linha azul com triângulos.
- As frentes frias se formam sozinhas mais ou menos a cada 1,5 hora, e podem ser desligadas na aba **Realismo**.
- **`/disasters coldfront [distância] [força%]`**.

### 🏠 Enchentes invadem casas
- A água da enchente agora entra nas construções por portas, alçapões, portões e cercas, enche os cômodos até o nível de fora e desce para os porões.
- As paredes seguram a água, assim como **sacos de areia na porta** e a **Porta de Abrigo**.
- A água de dentro escoa quando a enchente baixa.
- A água da enchente agora é barrenta, verde-amarronzada, como numa enchente de verdade.

## 🛠️ Correções
- No Ultra, a mesociclone não parece mais um disco escuro sólido vista de baixo.
- No Ultra, a ligação entre o funil e a nuvem não vira mais uma bola cinza gigante em tornados finos.
- As texturas das nuvens agora são suavizadas, em vez de pixeladas.

---

# Natural Disasters: Supercell — 1.3.0

## ✨ New

### 🌀 Hurricanes
- Form over warm oceans (more often during El Niño), strengthen over the sea and weaken over land, curving towards the pole.
- A calm **eye**, a violent **eyewall** and spiral **rain bands**, all visible in the sky and on the radar.
- Hurricane-force wind pushes you when you are out in the open, heavy rain and fog, and storm surge floods the coast.
- Rain bands can spawn tornadoes.
- **`/disasters hurricane [category] [distance]`**.

### 🌋 Volcanoes
- Generated in new terrain. A **Volcanoes** button on the Create World screen turns them on or off, and remembers your last choice.
- Eruptions in five phases: **tremors**, **gases**, an **explosion** that throws lava bombs, **lava** pouring down the sides in rivers, and **rest**. The lava cools into obsidian and basalt.
- Visible on the radar, with an ash plume in the sky.
- **`/disasters volcano erupt`**, **`/disasters volcano create [height]`**.

### 🌪️ Cinematic tornadoes (Ultra preset)
- New **Cinematic** funnel detail, enabled by the **Ultra** preset.
- **Funnel:** soft volumetric layers with no hard outline, a stronger sunlit and shadowed side, dust colouring the lower funnel, and a top that blends into the cloud base.
- **Surroundings:**
  - a striated, stacked mesocyclone above the wall cloud;
  - a debris sheath rising around the base;
  - rain curtains wrapping around the circulation (wedges and El Reno are almost hidden in the rain);
  - inflow scud spiralling into the wall cloud.

### 🚨 New tornado siren
- A louvered control box with a long **rotating horn**, like real outdoor warning sirens.
- The horn sweeps round while the siren wails, and the sound gets louder each time it points at you.

### 🧱 New blocks
- **Anemometer:**
  - its cups spin with the local wind;
  - right-click shows the speed (km/h and m/s) and where the wind comes from;
  - gives a redstone signal of 0–15 (15 = 300 km/h).
- **Barometer:** the needle moves from *Very dry* to *Storm* as storms, hurricanes and tornadoes approach. A comparator can read it, so you can build automatic alarms.
- **Reinforced blocks**: Reinforced Concrete, Stone Bricks, Bricks, Planks and Glass.
  - No disaster can destroy them: tornadoes up to EF5, hurricanes, tsunamis and earthquakes.
  - Recipe: 8 blocks around 1 iron ingot.
- **Storm Shelter Door** and **Storm Cellar Hatch**: steel, disaster-proof, and open by hand.
- **Sandbags**: hold back tsunami waves and hurricane storm surge.

## 🛠️ Fixes
- Dust and clouds behind a tornado are no longer drawn over the funnel.
- `/disasters tornado` now suggests the categories 1–5, so all tornado types show up in the suggestions instead of only `firenado`.

---

# Natural Disasters: Supercell — 1.3.0 (Português)

## ✨ Novidades

### 🌀 Furacões
- Se formam sobre oceanos quentes (com mais frequência durante o El Niño), ganham força no mar, enfraquecem em terra e fazem a curva em direção ao polo.
- Têm um **olho** calmo, uma **parede do olho** violenta e **bandas de chuva** em espiral, tudo visível no céu e no radar.
- Ao ar livre, o vento com força de furacão empurra você, com chuva forte e neblina, e a maré de tempestade inunda o litoral.
- As bandas de chuva podem gerar tornados.
- **`/disasters hurricane [categoria] [distância]`**.

### 🌋 Vulcões
- Aparecem em terrenos novos. Um botão **Vulcões** na tela de criar mundo liga ou desliga, e lembra a última escolha.
- As erupções têm cinco fases: **tremores**, **gases**, uma **explosão** que lança bombas de lava, **lava** descendo as encostas em rios, e **repouso**. A lava esfria e vira obsidiana e basalto.
- Aparecem no radar, com uma pluma de cinzas no céu.
- **`/disasters volcano erupt`**, **`/disasters volcano create [altura]`**.

### 🌪️ Tornados cinemáticos (predefinição Ultra)
- Novo detalhe de funil **Cinemático**, ativado pela predefinição **Ultra**.
- **Funil:** camadas de vapor suaves, sem contorno duro, lado iluminado pelo sol e lado de sombra mais marcados, poeira tingindo a parte de baixo e um topo que se funde com a base da nuvem.
- **Em volta do tornado:**
  - mesociclone em camadas sobre a nuvem-parede;
  - manto de detritos subindo em volta da base;
  - cortinas de chuva envolvendo a circulação (cunhas e El Reno ficam quase escondidos na chuva);
  - fragmentos de nuvem (scud) entrando em espiral na nuvem-parede.

### 🚨 Nova sirene de tornado
- Uma caixa de controle com venezianas e uma longa **corneta giratória**, como as sirenes de alerta de verdade.
- A corneta gira enquanto a sirene toca, e o som fica mais alto cada vez que ela aponta para você.

### 🧱 Blocos novos
- **Anemômetro:**
  - as conchas giram com o vento local;
  - com o botão direito, mostra a velocidade (km/h e m/s) e de onde vem o vento;
  - gera sinal de redstone de 0 a 15 (15 = 300 km/h).
- **Barômetro:** o ponteiro vai de *Muito seco* até *Tempestade* conforme tempestades, furacões e tornados se aproximam. Um comparador consegue ler o barômetro, então dá para montar alarmes automáticos.
- **Blocos reforçados**: Concreto Armado, Tijolos de Pedra, Tijolos, Tábuas e Vidro Reforçados.
  - Nenhum desastre consegue destruí-los: tornados até EF5, furacões, tsunamis e terremotos.
  - Receita: 8 blocos em volta de 1 barra de ferro.
- **Porta de Abrigo** e **Alçapão de Abrigo**: de aço, resistem a desastres e abrem com a mão.
- **Sacos de Areia**: seguram as ondas de tsunami e a maré de tempestade dos furacões.

## 🛠️ Correções
- A poeira e as nuvens atrás de um tornado não aparecem mais por cima do funil.
- `/disasters tornado` agora sugere as categorias 1 a 5, então todos os tipos de tornado aparecem nas sugestões, e não só `firenado`.

---

# Natural Disasters: Supercell — 1.2.0

## ✨ New

### ⚙️ In-game settings (key **N**, or Mods → Natural Disasters → Config)
- **Graphics tab** (per player): presets **Low / Medium / High / Ultra**, plus particles, dust cloud, funnel detail, block debris, ground effects, cloud distance, storm clouds, replace vanilla clouds and camera shake.
- **Adaptive performance**: particles and effects are reduced automatically when your FPS drops.
- **Realism tab** (server, operators / world owner only, applies to everyone): presets **Light / Balanced / Realistic / Extreme**, plus block damage, destruction, flying blocks, limits, max EF, storm and disaster frequency, and turning floods, earthquakes, tsunamis and sandstorms on or off.

### 🔥 Firenado shapes
- **`/disasters tornado firenado [shape] [category] [distance] [start]`**: shapes are classic, wedge, rope, landspout, multivortex (burning sub-vortices) and El Reno.
- A tornado crossing lava now becomes a firenado **of its own shape** (a wedge becomes a wedge of fire).

### 🌊 More natural disasters
- **Earthquakes** are more frequent (about one every 40 minutes per player). Small quakes are common and strong ones rare, and strong quakes are felt further away.
- **Strong earthquakes near the sea** can cause tsunamis.
- **Undersea earthquakes**: near the ocean, a quake strikes offshore, you feel the tremor, and then the tsunami arrives.
- **Sandstorms** are more frequent in deserts.
- New **Disaster frequency** option (0–500%).

## 🛠️ Fixes & performance
- **Invisible flood water fixed**: every water block now renders itself, so floods are no longer invisible where tall grass, flowers or tree trunks were in the way.
- Floods now **cover tall grass, flowers and small plants** instead of leaving dry holes (the plants don't come back).
- **Multiplayer performance**: each tornado lifts at most **3 blocks per tick** (configurable), and flying blocks can be turned off entirely. This greatly reduces lag and disconnections on weaker computers.
- A global per-tick particle budget so several big tornadoes can't freeze the game.
- The mod is now licensed under **MIT**.

---

# Natural Disasters: Supercell — 1.2.0 (Português)

## ✨ Novidades

### ⚙️ Configurações dentro do jogo (tecla **N**, ou Mods → Natural Disasters → Config)
- **Aba Gráficos** (cada jogador): predefinições **Baixo / Médio / Alto / Ultra**, além de partículas, nuvem de poeira, detalhe do funil, detritos de blocos, efeitos no chão, distância das nuvens, nuvens de tempestade, substituir nuvens e tremor de câmera.
- **Desempenho adaptativo**: partículas e efeitos diminuem sozinhos quando o FPS cai.
- **Aba Realismo** (servidor, só operadores ou o dono do mundo, vale para todos): predefinições **Leve / Equilibrado / Realista / Extremo**, além de dano a blocos, destruição, blocos voando, limites, EF máximo, frequência de tempestades e de desastres, e ligar ou desligar enchentes, terremotos, tsunamis e tempestades de areia.

### 🔥 Formatos de tornado de fogo
- **`/disasters tornado firenado [formato] [categoria] [distância] [começo]`**: os formatos são clássico, cunha, corda, landspout, multivórtice (com sub-vórtices em chamas) e El Reno.
- Um tornado que passa sobre lava agora vira um tornado de fogo **com o seu próprio formato** (uma cunha vira uma cunha de fogo).

### 🌊 Desastres naturais mais frequentes
- **Terremotos** mais frequentes (cerca de 1 a cada 40 minutos por jogador). Tremores pequenos são comuns e os fortes, raros, e os fortes são sentidos mais longe.
- **Terremotos fortes perto do mar** podem causar tsunamis.
- **Terremotos submarinos**: perto do oceano, um terremoto acontece no mar, você sente o tremor e, logo depois, o tsunami chega.
- **Tempestades de areia** mais frequentes nos desertos.
- Nova opção **Frequência de desastres** (0 a 500%).

## 🛠️ Correções e desempenho
- **Água de enchente invisível corrigida**: cada bloco de água agora se desenha sozinho, então a enchente não fica mais invisível onde havia grama alta, flores ou troncos no caminho.
- As enchentes agora **cobrem grama alta, flores e plantas pequenas** em vez de deixar buracos secos (as plantas não voltam).
- **Desempenho no multiplayer**: cada tornado levanta no máximo **3 blocos por tick** (configurável), e dá para desligar os blocos voando. Isso reduz muito o lag e as desconexões em computadores mais fracos.
- Limite total de partículas por tick, para que vários tornados grandes não travem o jogo.
- O mod agora tem licença **MIT**.

---

# Natural Disasters: Supercell — 1.1.0

## ✨ New

### ⌨️ Weather command
- **`/disasters weather <sun|cloudy|rain|thunder|auto> [minutes]`** — force the weather (default 10 minutes, up to 24 hours).
  - `sun` clears the sky and removes storm cells.
  - `cloudy` gives a light grey overcast sky without rain.
  - `rain` and `thunder` place a storm cell over every player (visible on the radar).
  - `auto` hands control back to the weather engine.
  - While the weather is forced, no new storms form on their own.
- **`/disasters`** now works as an alias of `/disaster` for every command.

### 🌪️ More realistic tornadoes
- **Turbulent funnels** — the column is no longer a perfect cylinder: rotating bulges and irregular striations.
- **Sunlight** — the side facing the sun is brighter, changing with the time of day.
- **Condensation gap** — weak tornadoes (EF1–EF2) have a funnel that hangs above the ground, with only the debris whirl touching down.
- **Billowing dust cloud** at the base — a wide dome of dust that rises, spreads outwards and swirls with the vortex. Its size follows the category, and its colour the type: brown dust, dark smoke (firenado), white spray (waterspout).
- **Real debris** — particles with the texture of the ground being torn up (grass, dirt, sand, wood, biome-tinted leaves) spiral up the funnel, get flung out and fall back down.
- **Inflow** — dust dragged in along the ground from far outside the funnel, turning faster as it gets closer.

### 🟫 Ground effects
- **Cycloidal scour marks** — suction spots inside EF2+ tornadoes carve looping tracks in the grass.
- **Scoured ground** — grass, podzol, mycelium and paths are stripped down to dirt (coarse dirt for EF3+).
- **Debarked trees** — tree trunks that survive the wind lose their bark.
- **Flattened vegetation** — tall grass, ferns and flowers in the inflow are torn away.
- **Dirt kicked up** around the base with the texture of the ground block.
- **Dust skirt** racing around the base and a **shadow** on the ground.

## 🔧 Improvements
- Waterspouts skip ground effects (nothing to scour over water).
- More stable automated tests (tornadoes turning into firenadoes over leftover lava no longer count as a failure).

---

# Natural Disasters: Supercell — 1.1.0 (Português)

## ✨ Novidades

### ⌨️ Comando de clima
- **`/disasters weather <sun|cloudy|rain|thunder|auto> [minutos]`** — força o clima (padrão 10 minutos, até 24 horas).
  - `sun` limpa o céu e remove as células de tempestade.
  - `cloudy` deixa o céu nublado cinza-claro, sem chuva.
  - `rain` e `thunder` colocam uma célula de tempestade sobre cada jogador (aparece no radar).
  - `auto` devolve o controle ao motor de clima.
  - Enquanto o clima está forçado, não se formam tempestades novas sozinhas.
- **`/disasters`** agora funciona como atalho de `/disaster` para todos os comandos.

### 🌪️ Tornados mais realistas
- **Funis turbulentos** — a coluna não é mais um cilindro perfeito: ondulações que giram e estrias irregulares.
- **Luz do sol** — o lado virado para o sol fica mais claro, mudando com a hora do dia.
- **Funil suspenso** — tornados fracos (EF1–EF2) têm o funil de condensação acima do chão; só o redemoinho de detritos toca o solo.
- **Nuvem de poeira** na base — uma cúpula larga de poeira que sobe, se espalha e gira com o vórtice. O tamanho acompanha a categoria e a cor depende do tipo: poeira marrom, fumaça escura (tornado de fogo), borrifo branco (tromba d'água).
- **Detritos de verdade** — partículas com a textura do chão sendo arrancado (grama, terra, areia, madeira, folhas na cor do bioma) sobem em espiral, são arremessadas e caem de volta.
- **Vento de entrada** — poeira puxada pelo chão de longe em direção ao funil, girando cada vez mais rápido.

### 🟫 Efeitos no chão
- **Marcas cicloidais** — pontos de sucção dentro de tornados EF2+ deixam laços na grama.
- **Chão raspado** — grama, podzol, micélio e caminhos viram terra (terra grossa nos EF3+).
- **Árvores descascadas** — troncos que resistem ao vento perdem a casca.
- **Vegetação achatada** — grama alta, samambaias e flores na área de sucção são arrancadas.
- **Terra levantada** em volta da base com a textura do bloco do chão.
- **Saia de poeira** girando em volta da base e **sombra** no chão.

## 🔧 Melhorias
- A tromba d'água não aplica efeitos no chão (não há o que raspar sobre a água).
- Testes automáticos mais estáveis (tornados que viram tornado de fogo sobre lava que sobrou de outro teste não contam mais como falha).
