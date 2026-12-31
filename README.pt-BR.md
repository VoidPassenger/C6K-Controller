<div align="center">

<a href="README.md">English</a> &nbsp;·&nbsp; <strong>Português (Brasil)</strong> &nbsp;·&nbsp; <a href="README.es.md">Español</a>

# C6K Controller

[**Versão estável 3.0.0**](https://github.com/VoidPassenger/C6K-Controller/releases/tag/v3.0.0)

Controle remoto Android desenvolvido especificamente para a **TCL C6K de 2025**. A versão de 2026 ainda não foi testada.

**Android 9+** &nbsp;·&nbsp; **IR + Wi-Fi** &nbsp;·&nbsp; **Google TV**

[**Baixar APK**](https://github.com/VoidPassenger/C6K-Controller/releases/latest) &nbsp;·&nbsp; [Guia de compilação](docs/BUILD.md) &nbsp;·&nbsp; [GitHub Actions](https://github.com/VoidPassenger/C6K-Controller/actions/workflows/android.yml)

</div>

<table>
<tr>
<td align="center" width="25%"><strong>Controle</strong><br><br><a href="docs/screenshots/home.png"><img src="docs/screenshots/home.png" width="220" alt="Controle"></a></td>
<td align="center" width="25%"><strong>Aplicativos</strong><br><br><a href="docs/screenshots/apps.png"><img src="docs/screenshots/apps.png" width="220" alt="Aplicativos"></a></td>
<td align="center" width="25%"><strong>Configurações</strong><br><br><a href="docs/screenshots/settings.png"><img src="docs/screenshots/settings.png" width="220" alt="Configurações"></a></td>
<td align="center" width="25%"><strong>Notificação completa</strong><br><br><a href="docs/screenshots/notification.png"><img src="docs/screenshots/notification.png" width="220" alt="Notificação completa"></a></td>
</tr>
</table>

## Escolha a conexão

Toque em **Próximo**. Para sincronizar depois, escolha **Agora não**. Use o ícone no canto superior direito do controle para alternar entre infravermelho e Wi-Fi.

O controle acompanha o idioma do celular por padrão. Você pode escolher português do Brasil, inglês, espanhol, francês ou italiano nas [boas-vindas](docs/screenshots/welcome-pt-BR.png) ou em **[Configurações → Idioma](docs/screenshots/languages.png)**. Use **Idioma do sistema** para voltar ao modo automático. O app usa inglês se não houver uma tradução compatível.

| | Infravermelho | Wi-Fi |
| --- | --- | --- |
| Como conectar | Aponte o celular com emissor IR para a TV. É o modo inicial. | Conecte os dois aparelhos à mesma rede. Selecione a TV ou informe o IP local dela. |
| Entradas e números | Os botões **Entradas** e **123** abrem os menus da TV. | Escolha a entrada pelo nome ou use o teclado numérico no celular. |
| Aplicativos | Use os seis atalhos com códigos IR próprios. | Escolha aplicativos instalados ou digite o nome do pacote Android. |
| Digitação | Use o teclado na tela da TV. | Selecione um campo de texto na TV e digite no celular. |

O Wi-Fi usa o protocolo MagiConnect na rede local e reconecta à última TV. Um toque em Energia usa a conexão selecionada. Para ligar pelo Wi-Fi, a TV precisa manter a rede ativa em espera. Manter o botão de ligar pressionado sempre usa infravermelho.

Se o roteador mudar o IP, o controle procura a mesma TV na rede local e verifica a identidade dela antes de enviar comandos ao endereço novo. Se a rede bloquear a busca, toque no ícone de conexão, escolha **Wi-Fi** e digite o IP mostrado na TV. **Esquecer conexão Wi-Fi** remove a TV salva e mantém a sincronização do Google TV, os atalhos e os temas. O Google TV verifica a chave salva separadamente. Se a TV revogar a autorização, sincronize novamente.

### [Sincronizar controle](docs/screenshots/sync-pt-BR.png)

Conecte o celular e a TV à mesma rede Wi-Fi. Selecione sua TCL ou informe o IP. Digite os seis caracteres exibidos na TV para **C6K Controller**. Para parear depois ou trocar de TV, acesse **Configurações → Sincronizar controle**. O celular guarda o endereço e a identificação da chave pública da TV. O código fica apenas na memória durante a sincronização.

- **Google Assistente** envia a tecla de pesquisa pelo serviço de controle remoto do Google TV nos dois modos. No controle padrão por IR, apenas esse botão exige Wi-Fi. Os demais botões IR continuam disponíveis [sem rede](docs/screenshots/offline-pt-BR.png). O app começa a conectar à TV sincronizada assim que você abre o controle. O primeiro toque aguarda a conexão ficar pronta.
- **[Abrir pelo Google TV](docs/screenshots/link-pt-BR.png)** é uma alternativa para YouTube, Netflix, Prime Video, Disney+, Plex e Twitch. Toque e segure o ícone e escolha a opção. A abertura por link depende da versão do app na TV. O toque simples mantém os comandos IR ou MagiConnect. Consulte a [referência de links](https://www.home-assistant.io/integrations/androidtv_remote/#launching-activities).

## Personalize o controle

- O painel **[Aplicativos](docs/screenshots/apps-pt-BR.png)** começa com Netflix, YouTube, Prime Video, Disney+, Globoplay e TCL Channel. Toque no lápis para adicionar, reordenar ou substituir os atalhos. Recorte as imagens em 16:9, de preferência com 640 × 360 px. As imagens usam a mesma moldura arredondada de 16:9. Quando a TV só envia o ícone quadrado, o controle procura o banner do mesmo pacote no celular. Se não o encontrar, estende o fundo do ícone.
- **[Aparência](docs/screenshots/appearance-pt-BR.png)** inclui os temas Escuro, Claro, Amoled e [Roxo](docs/screenshots/purple.png). Escolha entre [dez cores de destaque](docs/screenshots/accent-pt-BR.png), [três ícones do aplicativo](docs/screenshots/launcher-pt-BR.png) e [três estilos de botão](docs/screenshots/buttons-pt-BR.png), incluindo Traço. O botão de ligar continua vermelho. Você também pode inverter as cores dos botões, exibir nomes e ajustar o tamanho e os cantos. O tema Roxo começa com destaque Violeta e cabeçalho escuro. Os canais ficam à esquerda e o volume à direita.
- O centro do direcional do ícone Controle acompanha a cor da carcaça nos temas [Escuro](docs/screenshots/launcher-pt-BR.png), [Claro](docs/screenshots/launcher-light-pt-BR.png), [Amoled](docs/screenshots/launcher-amoled-pt-BR.png) e [Roxo](docs/screenshots/launcher-purple-pt-BR.png).
- **[Design do controle](docs/screenshots/design-pt-BR.png)** reúne as opções Até o fim da tela, Com margens e [Controle sem borda](docs/screenshots/borderless-pt-BR.png). No celular, o app fica em retrato.
- **Ícone do aplicativo** oferece três desenhos adaptativos. O novo padrão, Controle, acompanha o tema. O botão central usa o mesmo tom das outras teclas, com um contorno fino nos modos escuro e [claro](docs/screenshots/launcher-light-pt-BR.png). Órbita e Original também usam a cor de destaque.
- **Personalizar entradas** permite dar nomes às portas HDMI e escolher ícones de console, reprodutor ou computador.
- **Widget e notificação** têm layouts independentes nos modos Simples, Completo, Multimídia, TV e Personalizado. No Personalizado, arraste, redimensione ou gire os botões. O Multimídia envia esquerda, OK e direita. O efeito depende do aplicativo aberto na TV.

O [widget completo](docs/screenshots/widget-full.png) ajusta o direcional ao espaço entre os botões laterais. Se aparecer apenas uma linha de atalhos, aumente o tamanho do widget na tela inicial.

## Tela de bloqueio

Em **Configurações → Tela de bloqueio**, ative **Mostrar na tela de bloqueio** e escolha [Simples](docs/screenshots/lock-simple.png) ou [Completo](docs/screenshots/lock-full.png). Expanda a notificação para usar o direcional. O layout normal volta ao desbloquear o celular.

O **[Painel ampliado](docs/screenshots/lock-panel-pt-BR.png)** coloca o controle em tamanho maior sobre a tela de bloqueio. Selecione essa opção em **[Layout da tela de bloqueio](docs/screenshots/lock-layout-pt-BR.png)** e toque em **Abrir painel** nas configurações ou na notificação. Deixe o painel aberto ao apagar a tela para vê-lo quando ela acender. Toque no × para fechar. O sistema pode pedir autenticação para abrir o painel.

O controle público oculta o nome da TV. Mesmo com o celular bloqueado, outra pessoa pode usar os botões para controlar a TV. O Android e o fabricante decidem quais botões podem aparecer ou exigir desbloqueio. Se aparecer apenas o ícone, toque nele ou expanda a notificação. Se nada aparecer, consulte **Visibilidade no Android**.

## Atualizações e suporte

Em **[Configurações → Aplicativo](docs/screenshots/app-settings.png)**, a opção **Avisar sobre atualizações** consulta o GitHub ao abrir ou voltar ao app, com intervalo mínimo de dois minutos entre consultas automáticas. Enquanto o controle fica aberto, a consulta ocorre a cada dez minutos. Desative-a para interromper as consultas automáticas. **Verificar atualizações** funciona a qualquer momento. A consulta não envia o nome da TV, o endereço IP local dela nem o histórico de comandos. A consulta exige uma versão pública no GitHub. Um APK com outra assinatura não pode atualizar o app instalado. O aviso automático fica visível por pelo menos dois segundos para evitar que você o feche por engano. O download fica disponível desde o início.

Se outro painel estiver aberto, o [aviso de atualização](docs/screenshots/update-alert-pt-BR.png) espera. Um ponto na engrenagem e um [cartão nas configurações](docs/screenshots/update-card-pt-BR.png) permitem reabrir o aviso. Depois que você o fecha, a mesma versão pode aparecer de novo ao voltar ao app após 30 minutos. Uma versão mais recente pode aparecer imediatamente. As imagens mostram uma versão de exemplo.

1. Escolha **Baixar e instalar**. O controle verifica o SHA-256, o pacote, a versão e a assinatura antes de salvar o APK em Downloads.
2. Se o Android pedir, ative **Permitir desta fonte** para o C6K Controller e volte ao app. Confirme a atualização no instalador do Android. No Android 9, salvar em Downloads também exige acesso ao armazenamento.
3. Em **[Sobre](docs/screenshots/about-pt-BR.png)**, toque em **GitHub** para acessar o repositório. Use a [página de problemas e sugestões](https://github.com/VoidPassenger/C6K-Controller/issues) para informar falhas ou pedir recursos.

O C6K Controller é um projeto sem fins lucrativos de **VoidPassenger**, testado somente na TCL C6K de 2025. O aplicativo é independente e não tem vínculo com a TCL. A empresa não presta suporte ao aplicativo.

## Instalação e verificação

Baixe o APK universal e o arquivo `SHA256SUMS` da [mesma versão](https://github.com/VoidPassenger/C6K-Controller/releases). Confira o SHA-256 antes de instalar. No Linux, execute `sha256sum -c SHA256SUMS`. No Windows, use `Get-FileHash .\C6K-Controller-*.apk -Algorithm SHA256` e compare o resultado com o valor publicado na versão.

| Requisito | Compatibilidade |
| --- | --- |
| Android | 9 (API 28) ou superior |
| Arquiteturas | ARMv7 (`armeabi-v7a`), ARM64 (`arm64-v8a`), `x86` e `x86_64` |
| Pacote | `io.github.voidpassenger.controllerc6k` |
| Hardware | O APK não usa bibliotecas nativas. Os comandos IR exigem um emissor. |

Se a TV não responder ao IR, acesse **Configurações → Testar infravermelho** e teste Volume + com a TV ligada. Comece com 38 kHz e depois tente 56 ou 58 kHz. O Android verifica o emissor, mas só a resposta da TV confirma o perfil.

[Compilação, testes e publicação](docs/BUILD.md) · [Relatar um problema](https://github.com/VoidPassenger/C6K-Controller/issues)

Projeto independente. A marca TCL, os nomes e as imagens dos aplicativos pertencem aos respectivos titulares.
