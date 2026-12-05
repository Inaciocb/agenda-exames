#!/usr/bin/env bash
# Confere os requisitos técnicos do PDF que nenhum teste JUnit pega (docs/ci/plan.md, decisão C3).
# Cada item sai como ✅ (ok), ❌ (falha) ou ⚠️ (aviso). Sai com código 1 se algum item falhar.
#
# Uso, na raiz do projeto:
#   ./scripts/verificar-requisitos.sh
#
# README_ESTRITO=1 faz as seções do README que faltam virarem falha. O padrão (0) as trata como aviso
# até a tarefa "README obrigatório", a última da feature 05 (docs/specs/05-agenda-do-dia/tasks.md; decisão C4).

set -u
cd "$(dirname "$0")/.."

README_ESTRITO=${README_ESTRITO:-0}
POM=backend/pom.xml
MIGRATIONS=backend/src/main/resources/db/migration

passou=0
falhou=0
avisos=0

ok()    { echo "  ✅ $1"; passou=$((passou + 1)); }
falha() { echo "  ❌ $1"; echo "     $2"; falhou=$((falhou + 1)); }
aviso() { echo "  ⚠️  $1"; echo "     $2"; avisos=$((avisos + 1)); }

# Arquivos de configuração do Spring (main e test), sem as linhas de comentário.
CONFIGS=$(find backend/src -path '*/resources/*' -type f \
    \( -name 'application*.yml' -o -name 'application*.yaml' -o -name 'application*.properties' \) | sort)
config_sem_comentarios() { [ -n "$CONFIGS" ] && grep -hv '^[[:space:]]*#' $CONFIGS; }

# Configuração + propriedades escritas no código Java no formato "chave=valor"
# (@SpringBootTest(properties = ...), @TestPropertySource), que também mudam o comportamento nos testes.
# Linhas de comentário Java (//, /*, *) ficam de fora. Lacunas conhecidas: docs/ci/plan.md, CR7.
JAVA=$(find backend/src -type f -name '*.java' | sort)
config_e_codigo() {
    config_sem_comentarios
    [ -n "$JAVA" ] && grep -h -E 'ddl|hbm2ddl|schema-generation|flyway' $JAVA | grep -vE '^[[:space:]]*(//|/\*|\*)'
}

# Aspas opcionais em volta de chave e valor: "ddl-auto": "create" e ddl-auto: 'create' também contam.
Q="[\"']?"

# pom.xml sem os comentários XML: uma dependência comentada não conta como declarada.
POM_LIMPO=$(perl -0pe 's/<!--.*?-->//sg' "$POM")
tem_dependencia() { grep -q "<artifactId>$1</artifactId>" <<< "$POM_LIMPO"; }

# Bloco de uma tag do pom.xml (sem comentários), da abertura ao fechamento. $1 = nome da tag.
bloco_do_pom() { perl -0ne "print \$1 if /(<$1>.*?<\/$1>)/s" <<< "$POM_LIMPO"; }

# ------------------------------------------------------------------------------------------------
echo "== Schema só pelo Flyway (PDF: \"Não use spring.jpa.hibernate.ddl-auto para criar ou alterar tabelas\")"

# Três chaves fazem o Hibernate/JPA gerar schema: ddl-auto, hibernate.hbm2ddl.auto e
# jakarta.persistence.schema-generation.database.action. Só validate (ou none) é aceito em qualquer uma.
valores_ddl=$(config_e_codigo \
    | grep -oE "(ddl-auto|hbm2ddl\.auto|schema-generation\.database\.action)$Q[[:space:]]*[:=][[:space:]]*$Q[A-Za-z_-]+" \
    | sed -E "s/.*[:=][[:space:]]*[\"']?//" | sort -u)
proibidos=$(grep -vxE 'validate|none' <<< "$valores_ddl" | grep -v '^$')
if ! config_sem_comentarios | grep -qE "ddl-auto$Q[[:space:]]*[:=][[:space:]]*${Q}validate"; then
    falha "ddl-auto em validate" "nenhum ddl-auto: validate nos application*.yml/properties"
elif [ -n "$proibidos" ]; then
    falha "ddl-auto em validate" "valores que geram schema encontrados: $(echo $proibidos) (só validate é aceito)"
else
    ok "ddl-auto é validate; nenhuma configuração nem teste gera schema pelo Hibernate"
fi

if config_e_codigo | grep -qE "generate-ddl$Q[[:space:]]*[:=][[:space:]]*${Q}true"; then
    falha "Sem spring.jpa.generate-ddl" "generate-ddl: true cria tabelas pelo Hibernate"
else
    ok "spring.jpa.generate-ddl não está ligado"
fi

quantidade=$(find "$MIGRATIONS" -maxdepth 1 -type f -name 'V*__*.sql' 2>/dev/null | wc -l | tr -d ' ')
if [ "$quantidade" -gt 0 ]; then
    ok "Migrations do Flyway em db/migration: $quantidade arquivo(s) V<n>__*.sql"
else
    falha "Migrations do Flyway" "nenhum V<n>__*.sql em $MIGRATIONS"
fi

# Flyway desligado: "spring.flyway.enabled=false" (properties) ou "enabled: false" dentro do bloco
# "flyway:" (YAML). O awk acompanha a indentação para saber quando o bloco termina.
flyway_desligado=0
# "management.endpoint.flyway.enabled" é do actuator e não desliga as migrations: fica de fora.
if config_e_codigo | grep -v 'management\.' | grep -qE "flyway\.enabled$Q[[:space:]]*[:=][[:space:]]*${Q}false"; then
    flyway_desligado=1
fi
for arquivo in $CONFIGS; do
    if awk '
        /^[[:space:]]*#/ || /^[[:space:]]*$/ { next }
        { recuo = match($0, /[^ ]/) }
        dentro && recuo <= recuo_flyway { dentro = 0 }
        dentro && /^[[:space:]]*enabled:[[:space:]]*["\047]?false/ { achou = 1 }
        /^[[:space:]]*flyway:[[:space:]]*$/ { dentro = 1; recuo_flyway = recuo }
        END { exit !achou }' "$arquivo"; then
        flyway_desligado=1
    fi
done
if [ "$flyway_desligado" -eq 1 ]; then
    falha "Flyway ligado" "spring.flyway.enabled: false desliga as migrations"
else
    ok "Flyway não está desligado"
fi

# ------------------------------------------------------------------------------------------------
echo
echo "== Stack (PDF: Java, Spring Boot, PostgreSQL, Flyway, Maven, JUnit 5 + Mockito)"
echo "   O PDF aceita Java 17, 21 ou 25 e Spring Boot 3 ou 4. Java 21 e Boot 3.5.16 são escolhas da"
echo "   constituição §12 (docs/specs/00-constituicao.md), dentro disso; \"sem H2\" decorre do PostgreSQL 17 dela."

java=$(grep -oE '<java.version>[^<]+' <<< "$POM_LIMPO" | sed 's/<java.version>//')
[ "$java" = "21" ] && ok "Java 21 no pom.xml" || falha "Java 21 no pom.xml" "java.version encontrado: '${java:-nenhum}'"

# Só o bloco <parent>: ali o único <version> é o do spring-boot-starter-parent, em qualquer ordem de tags.
pai=$(bloco_do_pom parent)
boot=""
grep -q '<artifactId>spring-boot-starter-parent</artifactId>' <<< "$pai" \
    && boot=$(grep -oE '<version>[^<]+' <<< "$pai" | sed 's/<version>//')
[ "$boot" = "3.5.16" ] && ok "Spring Boot 3.5.16 (parent do pom.xml)" \
                       || falha "Spring Boot 3.5.16" "versão do spring-boot-starter-parent: '${boot:-nenhuma}'"

for dependencia in spring-boot-starter-web spring-boot-starter-data-jpa spring-boot-starter-validation \
                   flyway-core flyway-database-postgresql postgresql spring-boot-starter-test; do
    tem_dependencia "$dependencia" && ok "Dependência $dependencia" \
                                   || falha "Dependência $dependencia" "não declarada no pom.xml"
done

starter_test=$(perl -0ne 'print $1 if m{(<dependency>(?:(?!</dependency>).)*?<artifactId>spring-boot-starter-test</artifactId>.*?</dependency>)}s' <<< "$POM_LIMPO")
if grep -qi 'mockito' <<< "$starter_test"; then
    falha "JUnit 5 + Mockito" "o spring-boot-starter-test exclui o Mockito"
else
    ok "JUnit 5 + Mockito vêm do spring-boot-starter-test (sem exclusão do Mockito)"
fi

if [ -x backend/mvnw ] && [ -f backend/.mvn/wrapper/maven-wrapper.properties ]; then
    ok "Maven Wrapper (backend/mvnw executável e .mvn/wrapper)"
else
    falha "Maven Wrapper" "falta backend/mvnw executável ou backend/.mvn/wrapper/maven-wrapper.properties"
fi

if grep -qiE '<groupId>com\.h2database</groupId>|<artifactId>h2</artifactId>' <<< "$POM_LIMPO" \
   || config_sem_comentarios | grep -qi 'jdbc:h2'; then
    falha "Sem H2" "H2 encontrado no pom.xml ou nas configurações: o banco é o PostgreSQL"
else
    ok "Sem H2 (nem no pom.xml nem nas configurações)"
fi

if config_sem_comentarios | grep -q 'jdbc:postgresql:'; then
    ok "Datasource aponta para PostgreSQL"
else
    falha "Datasource PostgreSQL" "nenhuma url jdbc:postgresql: nas configurações"
fi

# ------------------------------------------------------------------------------------------------
echo
echo "== README (PDF: Requisitos técnicos, item 4, e Entrega)"

# Títulos do README fora dos blocos de código (```): lá dentro, "# sobe o banco" é comentário de shell.
TITULOS=""
[ -f README.md ] && TITULOS=$(awk '/^[[:space:]]*```/ { codigo = !codigo; next } !codigo && /^#/' README.md)

# Procura um título (#, ##, ...) do README que case com a expressão. $3 = "-i" para ignorar maiúsculas.
secao_do_readme() {
    local descricao=$1 expressao=$2 opcao=${3:-}
    if grep -qE $opcao "^#{1,6}[[:space:]].*($expressao)" <<< "$TITULOS"; then
        ok "README: $descricao"
    elif [ "$README_ESTRITO" = "1" ]; then
        falha "README: $descricao" "nenhum título do README.md trata disso"
    else
        aviso "README: $descricao" "nenhum título do README.md trata disso (aviso até a tarefa \"README obrigatório\" da feature 05)"
    fi
}

secao_do_readme "como subir o banco"           'subir.*banco'                          -i
secao_do_readme "como rodar a aplicação"       '(rodar|executar|subir).*aplica'        -i
secao_do_readme "como rodar os testes"         '(rodar|executar).*testes'              -i
secao_do_readme "decisões tomadas"             'decis'                                 -i
secao_do_readme "o que faria com mais tempo"   'mais tempo'                            -i
# "IA" em maiúsculas e como palavra inteira: com -i, "ia" casaria dentro de qualquer palavra.
secao_do_readme "uso de IA"                    '(^|[^[:alpha:]])IA([^[:alpha:]]|$)|[Ii]ntelig[eê]ncia [Aa]rtificial'

# ------------------------------------------------------------------------------------------------
echo
echo "== Resultado: $passou ok, $falhou falha(s), $avisos aviso(s)"
[ "$falhou" -eq 0 ]
