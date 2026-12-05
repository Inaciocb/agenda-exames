# Spec 01: Pacientes

## Objetivo
Cadastrar e consultar os pacientes que serão agendados. O CPF identifica o paciente de forma única; por isso ele precisa ser válido e não pode se repetir, com ou sem máscara.

## Rotas
- `/pacientes`: cadastra paciente
- `/pacientes/{id}`: busca paciente

## Dados
| Campo | Obrigatório | Regra |
|---|---|---|
| nome | sim | não pode ser vazio nem só espaços; até 150 caracteres [Decisão] |
| cpf | sim | válido, único, aceito como `00000000000` ou `000.000.000-00`, guardado só com números |
| dataNascimento | sim | não pode estar no futuro |
| telefone | não | texto livre, até 20 caracteres [Decisão] |
| email | não | se informado, precisa ter formato de e-mail; até 150 caracteres [Decisão] |

## Critérios de aceite

**PAC-01 Cadastro válido**
Dado o CPF `905.127.386-02`, quando cadastro "Elisa Martins Costa", nascida em 1990-05-05, telefone "(11) 90000-0005" e sem e-mail,
então o paciente é criado e a resposta traz o id gerado, `cpf: "90512738602"` e `email: null`.

**PAC-02 CPF é guardado só com números**
Dado um CPF válido com máscara, quando cadastro, então ele é armazenado e devolvido sem pontos e hífen.

**PAC-03 CPF com dígito verificador errado**
Quando cadastro com CPF `529.982.247-26`, então recebo **dados inválidos** com a mensagem "CPF inválido".

**PAC-04 CPF com todos os dígitos iguais**
Quando cadastro com CPF `111.111.111-11` (ou qualquer sequência repetida), então recebo **dados inválidos**, mesmo que o cálculo dos dígitos "feche".

**PAC-05 CPF com quantidade errada de dígitos**
Quando cadastro com CPF de menos de 11 dígitos (ex.: `5299822472`) ou mais de 11, então recebo **dados inválidos**.

**PAC-06 Formatos aceitos para o CPF** [Decisão]
O CPF é aceito em exatamente dois formatos: só dígitos (`52998224725`) ou com a máscara padrão (`529.982.247-25`). Espaços nas pontas são removidos antes da validação.
Qualquer outro formato recebe **dados inválidos**: letras (`529a982247-25`), pontuação fora do lugar (`5.2.9-98224725`) ou espaços no meio.
*Motivo: "com ou sem máscara" significa a máscara do CPF, não qualquer combinação de pontos e hífens. Descartar tudo que não é dígito aceitaria lixo.*

**PAC-07 CPF repetido, com ou sem máscara**
Dado que existe paciente com CPF `16899535009`, quando cadastro outro com `168.995.350-09`, então recebo **conflito** com a mensagem "Já existe paciente com este CPF".

**PAC-08 Campos obrigatórios**
Quando omito nome, CPF ou data de nascimento, então recebo **dados inválidos** indicando cada campo que faltou.

**PAC-09 Nascimento no futuro**
Quando a data de nascimento é posterior a hoje, então recebo **dados inválidos**. Nascimento hoje é aceito. [Decisão]

**PAC-10 Campos opcionais**
Quando omito telefone e e-mail, ou os envio em branco (`""` ou só espaços), o cadastro é aceito e eles voltam como `null`. Quando informo um e-mail sem formato válido (ex.: `ana@`), recebo **dados inválidos**. [Decisão]
*Motivo: o enunciado não exige validar o e-mail; a validação é uma regra a mais, barata e que evita dado inútil no cadastro.*

**PAC-11 Buscar paciente existente**
Dado o paciente 1, quando busco `/pacientes/1`, então recebo seus dados.

**PAC-12 Buscar paciente inexistente**
Quando busco um id que não existe, então recebo **não encontrado** com a mensagem "Paciente {id} não encontrado".

**PAC-13 Tamanho máximo dos textos** [Decisão]
Quando o nome tem mais de 150 caracteres, o telefone mais de 20 ou o e-mail mais de 150, então recebo **dados inválidos** indicando o campo.
*Motivo: são os limites das colunas do banco (V1). Sem esta regra, o excesso chegaria ao banco e viraria erro interno, e não uma resposta clara.*

## Fora de escopo
Editar, excluir e listar pacientes. Validar formato de telefone.
