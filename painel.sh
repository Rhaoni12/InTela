#!/bin/bash
cd /home/rhaoni/LocalDrop

while true; do
    echo ""
    echo "========================================="
    echo "      LOCALDROP - PAINEL DE CONTROLE     "
    echo "========================================="
    echo "1) Salvar versão atual (Criar Ponto Seguro)"
    echo "2) Desfazer última alteração (Voltar ao último Ponto Seguro)"
    echo "3) Gerar arquivo .TXT para enviar ao Chat"
    echo "4) Compilar APK (Limpa erros invisíveis + Build)"
    echo "5) Ver histórico de versões salvas"
    echo "0) Sair"
    echo "========================================="
    read -p "Escolha uma opção: " opt

    case $opt in
        1)
            read -p "Nome/resumo desta versão (ex: v1.0 base): " msg
            git add -A
            git commit -m "${msg:-Checkpoint manual}"
            echo ">> Versão salva com segurança."
            ;;
        2)
            git reset --hard HEAD
            git clean -fd
            echo ">> Projeto restaurado para o último Ponto Seguro."
            ;;
        3)
            python3 -c '
import os

exts = (".kt", ".java", ".kts", ".pro")
found = []

for root, dirs, files in os.walk("."):
    dirs[:] = [d for d in dirs if d not in (".git", ".gradle", "build", ".idea")]
    for f in sorted(files):
        path = os.path.join(root, f).lstrip("./")
        if f.endswith(exts) or f == "AndroidManifest.xml":
            found.append(path)

with open("/home/rhaoni/LocalDrop_para_chat.txt", "w", encoding="utf-8") as out:
    for path in sorted(found):
        try:
            with open(path, "r", encoding="utf-8") as f:
                out.write(f"=== FILE: {path} ===\n{f.read()}\n\n")
        except Exception:
            pass
print(f">> {len(found)} arquivos exportados.")
'
            echo ">> Arquivo pronto em: /home/rhaoni/LocalDrop_para_chat.txt"
            ;;
        4)
            find . -type f \( -name "*.kt" -o -name "*.kts" -o -name "*.xml" -o -name "*.java" \) -exec sed -i 's/\xC2\xA0/ /g' {} +
            ./gradlew assembleDebug
            ls -lh app/build/outputs/apk/debug/app-debug.apk
            ;;
        5)
            git log --oneline -n 10
            ;;
        0)
            break
            ;;
        *)
            echo "Opção inválida."
            ;;
    esac
done
