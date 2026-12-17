# Leitor de Livros

App Android para ler novels e livros offline.

- Estante com capas, temas escuro, claro e sépia, tamanho de letra e marcação de onde a leitura parou
- Abre arquivos EPUB e TXT, que ficam guardados só no celular
- Busca atualizações sozinho quando há internet

## Como está organizado

| Caminho | O que é |
|---|---|
| `index.html` | O leitor, sem nenhuma novel |
| `leitor/` | Modelo da página e script que monta tudo |
| `app/` | Código do app Android (Java + WebView) |
| `conteudo.enc` | Novels do app, criptografadas com AES-256-GCM |
| `versao.json` | Número da versão que o app consulta |

A chave do conteúdo e a de assinatura do app não ficam neste repositório.
