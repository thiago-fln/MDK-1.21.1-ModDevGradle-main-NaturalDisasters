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
