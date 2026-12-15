# Port para Minecraft 26.4 (em partes)

Feito sobre o 26.3. NÃO compilado (sem jar do jogo aqui). Fontes: post do Fabric para o 26.4 (fabricmc.net/2026/12/08/264.html) e guia de portabilidade 26.3 -> 26.4.

## Parte 1 — build (FEITA)
- Minecraft 26.4, Fabric Loader 0.20.1, Loom 1.19-SNAPSHOT, Gradle 9.8.0, Java 25.
- Fabric API `0.169.2+26.4` (versão vista só num link de javadoc do post: confirme em https://fabricmc.net/develop e ajuste `fabric_version` se o Gradle não achar).
- fabric.mod.json: minecraft `~26.4`, fabricloader `>=0.20.1`.

## Parte 2 — comandos (FEITA, NÃO compilada)
Fontes: post do Fabric 26.4 e a página "26.3 to 26.4" do Linen (que compilou os exemplos contra o jar do 26.4).
- `Perms.OP` (novo): `Commands.hasPermission(new PermissionCheck.Require(new Permission.HasCommandLevel(PermissionLevel.byId(2))))`. Substitui `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)` em Pvp/Tab/Spawn/Vanish/Hardcore (`.requires`) e em DynamicState/RelicDelivery/VanishState (`OP.test`).
  - Se o import de `net.minecraft.server.permissions.{Permission,PermissionCheck,PermissionLevel}` falhar, o equivalente do post do Fabric é `Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)` (classe `CommandPermissionLevels`, pacote a conferir). Só `Perms.java` precisa mudar.
- `.requires(...and(...))` e lambdas removidos. A condição de dinâmica foi para dentro do `executes`: `DynamicState.gate/onlyImdd/onlyRelics/onlyCs4/only(id, cmd)`. Os gates no `executes` ficam só como segurança extra. Para o comando SUMIR do tab fora da dinâmica (como no v12), ver "Parte 2b" abaixo.
  - `/relics` (root: IMDD ou CS4; `imdd`, `entregues`, `sortear`, `liberar`: IMDD; `cs4`: CS4), `/expurgo` (tudo IMDD), `/farms` (CS1), `/bandeira` (CS3, aberto a todos; `lista`/`dar` continuam só OP), `/totens` `/dupla` `/renegar` `/perdoar` (CS5), `/dinamica` (só OP).
  - `imddOp()`/`relicsOp()` e `Seasons.op(String)` foram removidos.
- `StringArgumentType`/`IntegerArgumentType` -> `StringArgument`/`IntegerArgument` (`net.minecraft.commands.arguments`), em todos os comandos. Assumido: `StringArgument.getString(ctx, nome)`, `.word()`, `.greedyString()`, `IntegerArgument.integer(min[,max])`, `.getInteger(ctx, nome)`.
- `.suggests(lambda)` -> `SuggestionProviders.serverOnly((server, ctx, builder) -> ...)` em ExpurgoCommand (`ONLINE_NAMES`, `ACTIVATORS`) e DynamicCommand (`SUGGEST_IDS`).
- Conferir na compilação: o terceiro parâmetro do lambda do `serverOnly` e o retorno (`CompletableFuture<Suggestions>`).
- `ClientCommandSourceMixin` (alvo `ClientSuggestionProvider#getOnlinePlayerNames`) e `ServerCommandSourceMixin` não foram mexidos: têm `require = 0`/@Pseudo, então não quebram o boot se o método sumiu; só deixariam de esconder nomes de quem está em vanish. Testar no jogo.

## Parte 2b — comandos somem do tab fora da dinâmica (FEITA, NÃO compilada)
- `dynamic/GatedCommands` (novo): em vez de esconder com `.requires` (que no 26.4 não aceita lambda), o comando é registrado/removido do dispatcher conforme a dinâmica. `GatedCommands.add(d, nome, condição, () -> builder)`.
- `DynamicState.switchTo` chama `GatedCommands.refresh()` e depois o `sendCommands` que já existia; no `SERVER_STARTED` chama `refresh()` depois do `load`.
- Remover nó usa reflexão nos mapas `children`/`literals`/`arguments` do `CommandNode` do Brigadier (não há remoção pública). Se falhar, loga erro e o comando fica visível, mas o gate no `executes` continua protegendo.
- Usado em: `/relics` (IMDD ou CS4), `/expurgo` (IMDD), `/farms` (CS1), `/bandeira` (CS3), `/totens` `/dupla` `/renegar` `/perdoar` (CS5).
- `/relics` é remontado conforme a dinâmica: `imdd`/`entregues`/`sortear`/`liberar` só com IMDD, `cs4` só com CS4.
- Testar: trocar de dinâmica com `/dinamica` e ver o tab; `/reload`; entrar no mundo depois de reiniciar.

## Parte 2c — erros do primeiro build real (CI) corrigidos
Build do GitHub Actions deu 17 erros. O que o compilador aceitou de verdade (Perms, StringArgument, IntegerArgument, serverOnly com 3 parâmetros, ClientRegs, DragonGlint) não apareceu entre os erros.
- `Commands#getDispatcher()` não existe mais no 26.4 -> `commands.performPrefixedCommand(source, comando)` (já era usado no Seasons). Trocado em SpawnState (2x), SpearRelic, StomperVault, Expurgo, Cs4Abilities, Cs4Players. Obs.: ele não lança exceção; erros do comando vão para o `source`, então o fallback do `catch` em Cs4Players (tellraw) deixa de rodar.
- `Mth.clamp(double,int,int)` sumiu -> `Math.clamp` (RelicAbilities). Mesma troca que o Meteor Client fez no 26.4.
- `Screen#addRenderableOnly` sumiu -> `addRenderableWidget` (DynamicScreen, 2x).
- `net.minecraft.commands.synchronization.SuggestionProviders` não existe mais. O pacote novo NÃO foi confirmado (o `SuggestionContext` está em `net.minecraft.commands.suggestions`). `dynamic/ServerSuggest` acha a classe por nome (4 pacotes candidatos) e chama `serverOnly` por reflexão. Quando souber o pacote certo, troque por import direto.
- F3 (ImddClient): `DebugScreenDisplayer.addToGroup` agora pede `DebugGroup` -> usei `addLine` (2 linhas). `debugEntries.setStatus` agora pede `ResourceKey<DebugScreenEntry>` -> `ClientRegs.key("DEBUG_SCREEN_ENTRY", MARCA)`.

## Parte 3 — cliente (FEITA, NÃO compilada)
Fontes: post do Fabric 26.4, página "26.3 to 26.4" do Linen, PR do NeoForge sobre client registries.
- `DynamicScreen`: não precisou de mudança. Ele só usa widgets (`Button`, `StringWidget`) e não sobrescreve `extractRenderState`/`extractBackground`, então a mudança para `GuiGraphicsExtractor` não o atinge.
- `SlotMixin`: não precisou de mudança. Injeta em `Slot#mayPlace`; o novo `Slot.Section` só afeta o construtor, e o mod não chama `new Slot(...)` (os menus estendem `ChestMenu`). Idem `RenderPipelines.GUI_TEXTURED`: o mod não usa.
- `DragonGlint`: `SpecialModelRenderers.ID_MAPPER.put(...)` não existe mais; agora é `Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, id, MAP_CODEC)`.
- `ImddClient`: a marca d'água do F3 passou a ser registrada em `BuiltInClientRegistries.DEBUG_SCREEN_ENTRY` (o PR do NeoForge cita esse registro; não confirmei se `DebugScreenEntries.register(...)` ainda existe, por isso não usei).
- `ClientRegs` (novo): faz esses dois registros achando `BuiltInClientRegistries` por nome, porque não consegui confirmar o pacote da classe. Tenta `net.minecraft.client.core.registries`, `net.minecraft.core.registries`, `net.minecraft.client.registries`, `net.minecraft.client`. Depois que compilar, troque por import direto.
- Não confirmados (podem falhar ao compilar ou ao subir o cliente):
  - `DebugScreenEntry#display(DebugScreenDisplayer, Level, LevelChunk, LevelChunk)` e `client.debugEntries.setStatus(...)` (ImddClient).
  - `SubmitNodeCollector#order(0).submitModel(...)`, `RenderTypes.armorCutoutNoCullGlint`, `SkullBlockRenderer.createModel` e a interface `ArmorRenderer` (DragonGlint). A versão 26.4 mexeu bastante em render; o Architectury diz que não há mais pose stack durante o draw de estágios de nível, mas isso não parece afetar o `submit` do mod.
- Mixins de cliente (todos com `require = 0`, então não derrubam o boot, só deixam de funcionar em silêncio se o alvo mudou): `GuiHeartsMixin` (`extractHeart`/`renderHeart`), `SkyRenderingMixin` (`renderMoon`), `ClientCommandSourceMixin` (o Architectury indica que o tipo de sugestão do cliente agora é `SuggestionContext`, então `getOnlinePlayerNames` pode ter mudado). Sem `require = 0` (falham o boot se o alvo mudar): `DragonHeadMixin` (`LivingEntityRenderer#extractRenderState(LivingEntity, LivingEntityRenderState, float)`), `PlayerInfoMixin` (`getPlayerInfo`), `PlayerNameMixin` (`Player#getName`). Testar no jogo: coração hardcore, lua vermelha, nomes escondidos no vanish, cabeça do dragão.

## Parte 4 — resto (FEITA, NÃO compilada)
Fontes: post do Fabric 26.4 (seção Fluids) e página "26.3 to 26.4" do Architectury.
Resultado: nenhuma mudança de código foi necessária. Busquei no código cada API listada:
- `Fluid`/`TagKey<Fluid>`: o mod não define fluidos nem usa `FluidTags`. Só usa `BlockState#getFluidState()` com `isEmpty()` e `isSource()` (RelicAbilities, linhas ~156 e ~198). Em 26.4 o `FluidState` continua existindo (agora com propriedades `level` e `source`; os tipos `flowing_water`/`flowing_lava` foram removidos). Não confirmei as assinaturas, mas nada indica mudança nesses dois métodos.
- `SoundType`/`BlockSoundSets`: o mod não usa. `ModBlocks` cria o Magma Congelado com `BlockBehaviour.Properties.ofFullCopy(Blocks.MAGMA_BLOCK).setId(key).noOcclusion()`, que copia o som do bloco original. Não confirmei a renomeação `SoundType` -> `BlockSoundSets` em fonte nenhuma; como o mod não referencia a classe, tanto faz.
- `FrostedMagmaBlock`: sem mudança. Os overrides `createBlockStateDefinition`, `tick` e `skipRendering` não aparecem em nenhuma fonte de 26.4 que eu achei como alterados.
- `BlockEntity#getUpdateTag`, `Item.Properties#spawnEgg`, `DispenserBlock.registerBehavior`: o mod não usa.
- Fabric API removido (`BlockEntityRendererRegistry`, `EntityRendererRegistry`, `ArgumentTypeRegistry`, `PoiHelper`): o mod não importa nenhum. Os imports de Fabric API que ele usa são eventos de lifecycle/entidade/jogador/rede/mensagem, `CommandRegistrationCallback` e `ArmorRenderer`; só `ArmorRenderer` é suspeito (ver parte 3).

## Próximo passo
Compilar de verdade (`./gradlew build` com Java 25) e corrigir os erros, começando por: `Perms.java` (imports de permissão), `StringArgument`/`IntegerArgument`, `SuggestionProviders.serverOnly`, `ClientRegs`, `ImddClient` e `DragonGlint`. Depois testar no jogo os itens "Silencioso" da parte 3.
