# 🌪️ Natural Disasters: Supercell

**Tornados realistas, supercélulas, furacões, frentes frias, vulcões, tsunamis, enchentes, terremotos e tempestades de areia, todos movidos por um motor de clima vivo.**

> *O céu está vivo.* Cada bioma tem temperatura, umidade e pressão próprias. Onde o ar quente e seco encontra o ar frio e úmido, nascem tempestades, e algumas delas viram supercélulas.

Disponível para **Minecraft 1.21.1** e **Minecraft 26.3** (NeoForge).

---

## ⛈️ Motor de Clima

- **Modelo atmosférico:** cada bioma tem temperatura, umidade e pressão próprias, com ciclo de dia e noite e variação lenta.
- **Frentes e supercélulas:** desertos ao lado de planícies ou oceanos criam frentes instáveis, que favorecem tempestades violentas.
- **Ciclo de vida da tempestade:** Chuva → Tempestade → **Nuvem-parede** girando → **Alerta de Tornado** → Toque no chão.
- **❄️ Frentes frias:** uma longa frente atravessa o mundo. Ela traz uma linha de tempestades sob uma **nuvem-prateleira** em degraus, depois uma faixa de chuva, mudança no vento e queda de até 11 °C na temperatura, e por fim ar mais frio e seco e céu limpo.
- **Alertas:** mensagens no chat e títulos na tela mostram a distância e a direção quando o perigo se aproxima.
- **Nuvens volumétricas** substituem as nuvens do jogo:
  - brancas no tempo bom, cinza-claro na chuva e escuras nas tempestades;
  - cumulonimbos altos, bigornas, colunas de chuva e nuvens-parede rebaixadas.

## 🌪️ Tornados

- **EF1 a EF5:** tamanho, velocidade de rotação e poder de destruição crescem com a intensidade.
- **Formação realista:** uma nuvem-parede se forma e o alerta é dado, depois o funil desce da nuvem enquanto o redemoinho de detritos sobe do chão até os dois se encontrarem.
- **Física de vórtice real:** mobs, jogadores, itens e blocos são puxados, girados, levantados e arremessados para fora do funil. Quem está dentro de uma construção fechada ou de uma caverna fica seguro até o tornado abrir a construção.
- **Dano aos blocos conforme a força:** terra, folhas e madeira são arrancadas, enquanto a pedra só fica arranhada (pedra → pedregulho → cascalho).
- **8 tipos de tornado:**

| Tipo | Descrição |
|---|---|
| **Clássico** | O tornado de livro. Alguns afinam e viram um funil fino e serpenteante antes de sumir. |
| **Multivórtice** | Um vórtice largo com 2 a 4 sub-vórtices violentos girando dentro dele. |
| **Cunha** | Uma parede enorme e escura de detritos tocando o chão, muitas vezes envolta em chuva. |
| **Corda** | Fino, comprido e se retorcendo pelo céu. |
| **Landspout** | Um tornado fraco e poeirento, de tempestades comuns. |
| **El Reno** | O tornado mais largo já registrado: envolto em chuva, com 4 a 6 sub-vórtices e mudanças bruscas de direção. |
| **Tornado de fogo** | Surge quando um tornado passa sobre lava ou grandes incêndios, e põe fogo em tudo. Mantém o formato do tornado que o originou. |
| **Tromba d'água** | Só se forma sobre oceanos e rios, e se desfaz em terra. |

- **Visual realista:** os funis balançam e se curvam (os fracos se curvam mais), e o funil de condensação nem sempre chega ao chão. Uma enorme **nuvem de poeira** se forma na base.
- **Detritos reais:** partículas com a textura do chão sendo arrancado (grama, terra, areia, madeira, folhas) são arremessadas e caem de volta.
- **Efeitos no chão:** saia de poeira, poeira de entrada vindo em espiral de longe, sombra no chão, **marcas cicloidais**, vegetação achatada e **árvores descascadas**.
- **Respeita o hemisfério:** os tornados giram no sentido anti-horário no norte e no horário no sul.

## 🎬 Predefinição Ultra

A predefinição gráfica **Ultra** busca o realismo de foto:

- **Nuvens 3D:** as nuvens próximas são volumes 3D de verdade, com lado iluminado pelo sol, topo claro, base achatada e escura e bordas suaves. As supercélulas mostram a mesociclone empilhada de "nave-mãe".
- **Tornados cinemáticos:**
  - funil de condensação liso e opaco, com estrias em espiral e ondulações subindo por ele;
  - fica escuro contra o sol e claro quando o sol está atrás de você;
  - em volta, um manto de detritos, cortinas de chuva e fragmentos de nuvem entrando em espiral.
- **Tempestades:**
  - relâmpagos piscando dentro das nuvens;
  - mammatus sob a bigorna;
  - céu mais escuro e esverdeado sob as supercélulas.
- **Hora dourada:** nuvens e tornados ficam alaranjados no nascer e no pôr do sol.
- **Perspectiva atmosférica:** as tempestades distantes se fundem numa névoa clara e azulada.
- **Tsunamis:** água verde-azulada funda, crista que se enrola e borrifo soprado do topo da onda.

## 🌀 Furacões

- Se formam sobre oceanos quentes (com mais frequência nos anos de La Niña, no norte), ganham força no mar e enfraquecem em terra, fazendo a curva em direção ao polo.
- Têm um **olho** calmo, uma **parede do olho** violenta e **bandas de chuva** em espiral, tudo visível no céu e no radar.
- Ao ar livre, o vento com força de furacão empurra você, com chuva forte e neblina. A **maré de tempestade** inunda o litoral, e as bandas de chuva podem gerar tornados.

## 🌋 Vulcões

- Aparecem em terrenos novos. Um botão **Vulcões** na tela de criar mundo liga ou desliga, e lembra a sua última escolha.
- As erupções têm cinco fases: **tremores** → **gases** → **explosão** com bombas de lava → rios de **lava** descendo as encostas → **repouso**. A lava esfria e vira obsidiana e basalto.

## 🌊 Outros Desastres

- **Tsunamis:** uma parede de água se forma no mar, atinge a costa, arrasta as entidades para dentro, destrói blocos frágeis, inunda a terra e depois recua. Terremotos fortes perto do mar podem causá-los.
- **Enchentes:**
  - tempestades fortes fazem rios e oceanos transbordarem;
  - a água enche os vales como lagos e **invade as casas** pelas portas e frestas, descendo até os porões;
  - ela é barrenta, temporária, e escoa por completo.
- **Terremotos:** tremor de câmera, fissuras abrindo o chão e tetos de cavernas desabando. Tremores pequenos são comuns e os grandes, raros.
- **Tempestades de areia:** só no deserto. Visibilidade quase zero, vento uivando e camadas de areia enterrando tudo aos poucos.

## 🌎 Clima

- **Hemisfério Norte ou Sul**, escolhido na tela de *Criar Novo Mundo*.
- Episódios de **El Niño e La Niña** duram **meses no tempo do jogo**. Eles mudam a temperatura, a umidade, a frequência de tempestades, a atividade de tornados e furacões e as secas, com efeitos opostos em cada hemisfério.

## 🧱 Blocos e Ferramentas de Sobrevivência

- **Máquina de Desastres:** escolha o desastre, a intensidade, a variante e a distância, e invoque. Cada um chega como chegaria na natureza: nuvem-parede e alerta antes do tornado, alerta antes da onda do tsunami, furacões vindos do oceano mais próximo, erupção de um vulcão próximo, tempestades chegando de longe.
- **Radar Meteorológico:** uma tela de radar funcional com 500 blocos de raio.
  - Mapa de refletividade (verde → amarelo → vermelho → magenta) com **ecos em gancho** nas supercélulas, além de um mapa térmico.
  - Marcadores de tornados, furacões, frentes frias, tsunamis, vulcões e terremotos.
  - Leituras ao vivo: temperatura, umidade, pressão, vento e El Niño / La Niña.
- **Sirene de Tornado:** uma caixa com venezianas e uma **corneta giratória**. Toca quando há um tornado EF2+ a até 200 blocos, fica mais alta toda vez que a corneta passa apontando para você, e emite sinal de redstone.
- **Anemômetro:** as conchas giram com o vento. Mostra a velocidade e a direção, e emite um sinal de redstone de 0 a 15.
- **Barômetro:** o ponteiro desce de *Muito seco* até *Tempestade* conforme o perigo se aproxima, e um comparador consegue ler o barômetro.
- **Blocos reforçados:** Concreto Armado, Tijolos de Pedra, Tijolos, Tábuas e Vidro Reforçados, que nenhum desastre consegue destruir. Cômodos construídos com eles mantêm seguros os mobs e jogadores lá dentro, mesmo num EF5.
- **Porta de Abrigo** e **Alçapão de Abrigo:** de aço, resistentes a desastres e à prova d'água.
- **Sacos de Areia:** seguram tsunamis, maré de tempestade e água de enchente. Coloque-os na porta de casa.

## ⚙️ Configurações no Jogo (tecla **N**)

- **Gráficos** (cada jogador): predefinições **Baixo / Médio / Alto / Ultra**, além de partículas, nuvem de poeira, detalhe do funil, detritos de blocos, efeitos no chão, distância das nuvens, nuvens de tempestade e tremor de câmera.
  - O **desempenho adaptativo** reduz os efeitos quando o FPS cai.
- **Realismo** (servidor, para operadores ou o dono do mundo): predefinições **Leve / Equilibrado / Realista / Extremo**, além de:
  - dano a blocos, blocos voando e seus limites, e o EF máximo;
  - frequência de tempestades e de desastres;
  - ligar ou desligar cada desastre.

## ⌨️ Comandos

Todos os comandos funcionam com `/disaster` e `/disasters` (só para operadores).

| Comando | O que faz |
|---|---|
| `/disasters tornado [categoria] [tipo] [distância] [começo]` | Cria um tornado (`começo`: `touchdown` ou `formed`) |
| `/disasters tornado firenado [formato] [categoria] [distância] [começo]` | Cria um tornado de fogo com o formato de outro tipo de tornado |
| `/disasters storm [supercell\|rain]` | Inicia uma tempestade vindo na sua direção |
| `/disasters coldfront [distância] [força%]` | Envia uma frente fria na sua direção |
| `/disasters hurricane [categoria] [distância]` | Forma um furacão sobre o oceano mais próximo |
| `/disasters tsunami [altura] [distância]` | Envia um tsunami a partir do oceano mais próximo |
| `/disasters volcano erupt` / `volcano create [altura]` | Faz o vulcão mais próximo entrar em erupção / cria um vulcão aqui |
| `/disasters flood [altura] [limite]` / `flood stop` | Inicia ou escoa uma enchente |
| `/disasters earthquake [magnitude]` | Inicia um terremoto |
| `/disasters sandstorm` | Inicia uma tempestade de areia |
| `/disasters weather <sun\|cloudy\|rain\|thunder\|auto> [minutos]` | Força o clima |
| `/disasters enso [el_nino\|la_nina\|neutral] [meses]` | Mostra ou força o El Niño / La Niña |
| `/disasters hemisphere [north\|south]` | Mostra ou muda o hemisfério do mundo |
| `/disasters info` / `clear` | Leituras do clima / remove todos os desastres |

## 🎨 Compatibilidade

- **NeoForge para Minecraft 1.21.1 ou 26.3**, necessário no servidor e no cliente.
- **Multiplayer:** funciona em servidores dedicados. Cada tornado tem um limite de blocos voando por tick, para que computadores mais fracos não sejam desconectados.
- **Shaders Iris** (1.21.1): um modo de compatibilidade é ativado automaticamente quando um pacote de shaders está ativo *(experimental)*.

---

*Idiomas: English e Português (Brasil). Licença: MIT.*
