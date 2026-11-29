# Trilhos — app Android + backend em micro-serviços

App para partilhar fotos e caminhadas dos sítios visitados. Trabalho prático de Computação Móvel.

- **App** (raiz do repositório): Kotlin + Jetpack Compose, com a mesma arquitetura das aulas práticas (TaskFlow): **Compose + MVVM + Navigation + Room + Retrofit + WorkManager**.
- **Backend** (pasta `backend/`): 6 micro-serviços **Python + FastAPI**, cada um com a sua base de dados, ligados por um **API Gateway (nginx)** e arrancados com **docker-compose**.

```
Trilhos/
├── app/                      ← código da app Android
├── backend/
│   ├── docker-compose.yml    ← arranca tudo
│   ├── gateway/nginx.conf    ← encaminha /users, /posts… para o serviço certo
│   ├── common/               ← código partilhado (BD, tokens JWT, chamadas entre serviços)
│   ├── users-service/        ← Pessoa A
│   ├── posts-service/        ← Pessoa B
│   ├── media-service/        ← Pessoa B
│   ├── interactions-service/ ← Pessoa C
│   ├── lists-service/        ← Pessoa C
│   ├── social-service/       ← Pessoa C
│   └── seed.py               ← cria dados de exemplo
└── README.md
```

---

## 1. App Android

### Abrir o projeto
1. Android Studio → **File › Open** → escolher a pasta `Trilhos`.
2. Esperar pelo *Gradle sync* (a primeira vez demora vários minutos). Se sugerir atualizar o AGP, por agora **ignorem**.
3. Correr no emulador. A app arranca com **dados falsos**, por isso funciona sem backend.
   - Login de teste (dados falsos): `andre`, `marta` ou `rui` com qualquer password.

### Dados falsos vs. backend real
Em `app/build.gradle.kts`:
```kotlin
buildConfigField("boolean", "USE_FAKE_DATA", "true")   // false = usar o backend (docker-compose)
buildConfigField("String", "BASE_URL", "\"http://10.0.2.2:8080/\"")   // gateway nginx
```
`10.0.2.2` é o `localhost` do PC visto a partir do emulador.
Se só um serviço estiver pronto, podem trocar só o repositório dele em `di/ServiceLocator.kt`.

### Estrutura da app e quem é dono de quê

| Pasta (em `app/src/main/java/com/grupo/trilhos/`) | O que tem | Dono |
|---|---|---|
| `model/` | Modelos de domínio (Post, User, Comment, …) e enums (Category, ContentType, SortOrder) | Todos |
| `data/remote/api/Apis.kt` | **Contrato da API**: uma interface Retrofit por micro-serviço | Todos |
| `data/remote/dto/` | JSON de cada serviço (`UsersDtos`, `PostsDtos`, `SocialDtos`) | Cada um o seu |
| `data/local/` | Room (cache offline do feed) + `SessionManager` (DataStore com o token) | B / A |
| `data/fake/FakeData.kt` | Dados falsos para trabalhar sem backend | Todos |
| `data/repository/` | Uma interface + versão Fake + versão Remote por módulo | ver abaixo |
| `di/ServiceLocator.kt` | Cria os repositórios (escolhe Fake ou Remote) | Todos |
| `viewmodel/` | Um ViewModel por ecrã + `AppViewModelProvider` (fábrica) | ver abaixo |
| `ui/screens/` | Ecrãs Compose, uma pasta por módulo | ver abaixo |
| `ui/components/` | PostCard, filtros, estrelas, avisos de erro… | Todos |
| `navigation/` | Rotas + NavHost + barra inferior | Todos |
| `location/` | GPS (`LocationHelper`) e nome do sítio a partir das coordenadas (`PlaceNameResolver`) | B |
| `media/` | `PhotoUriFactory` para a câmara | B |
| `worker/` | `SyncWorker` (cache do feed) e `NotificationWorker` (novidades) | B / C |
| `notifications/` | Canal e notificações locais | C |
| `util/ConnectivityObserver.kt` | Saber se há rede (degradação graciosa) | Todos |
| `util/Formatters.kt` | Distância, tempo e pace (ex.: "4:35 /km") das caminhadas/corridas | B |

---

## 2. Backend

### 2.1 Instalar o Docker (só uma vez)

**Ubuntu / Linux**
```bash
curl -fsSL https://get.docker.com | sh          # instala Docker Engine + docker compose
sudo usermod -aG docker $USER                   # permite usar docker sem sudo
# Terminar sessão e voltar a entrar (ou reiniciar) para o grupo "docker" ter efeito
docker run hello-world                          # teste: deve dizer "Hello from Docker!"
docker compose version                          # deve mostrar a versão do compose
```

**Windows / macOS**
1. Instalar o **Docker Desktop**: https://www.docker.com/products/docker-desktop/
   (no Windows, aceitar a instalação do WSL 2 se for pedida).
2. Abrir o Docker Desktop e esperar que diga *Engine running*.
3. Num terminal: `docker run hello-world` e `docker compose version`.

### 2.2 Arrancar o backend
```bash
cd backend
docker compose up --build        # a 1.ª vez demora (descarrega o Python e instala as bibliotecas)
```
Noutro terminal, para criar dados de exemplo:
```bash
cd backend
python3 seed.py                  # utilizadores andre / marta / rui com password 1234
```
Confirmar que funciona: abrir http://localhost:8080/health (deve mostrar `{"status":"ok"}`).

**Ligar a app ao backend:**
1. Em `app/build.gradle.kts`, mudar `USE_FAKE_DATA` para `"false"` e carregar em **Sync Now**.
2. Correr a app no emulador (▶ com a configuração **`app`**).
3. Perfil › Entrar com `andre` / `1234`.

O terminal do `docker compose up` fica "parado" a mostrar logs: é normal, o backend está a correr. Não o fechem.
(Ou usem `docker compose up --build -d` para correr em background, e `docker compose logs -f` para ver os logs.)

### 2.3 Endereços úteis

| Serviço | Dono | Prefixo no gateway | Documentação / testar no browser |
|---|---|---|---|
| gateway (nginx) | Todos | — | http://localhost:8080/health |
| users-service | A | `/auth`, `/users` | http://localhost:8001/docs |
| posts-service | B | `/posts` | http://localhost:8002/docs |
| media-service | B | `/media` | http://localhost:8003/docs |
| interactions-service | C | `/interactions` | http://localhost:8004/docs |
| lists-service | C | `/lists` | http://localhost:8005/docs |
| social-service | C | `/social` | http://localhost:8006/docs |

Em cada `/docs` dá para experimentar os endpoints. Para os que precisam de login: fazer `POST /auth/login`
no 8001, copiar o `token`, e no `/docs` do outro serviço carregar em **Authorize** e colar o token.

### 2.4 Comandos do dia a dia
```bash
docker compose up --build                    # arrancar tudo (reconstrói o que mudou)
docker compose up --build posts-service      # reconstruir/arrancar só um serviço
docker compose logs -f posts-service         # ver os logs de um serviço
docker compose stop interactions-service     # parar um serviço (testar degradação graciosa!)
docker compose down                          # parar tudo (os dados ficam guardados)
docker compose down -v                       # parar tudo e APAGAR os dados (só deste projeto)
```

### 2.5 Como os serviços se ligam
- **Cada serviço** tem `main.py` (endpoints FastAPI), `db.py` (tabelas SQLite e consultas) e `Dockerfile`.
  A base de dados de cada um fica num volume Docker próprio, por isso são independentes.
- **Login**: o users-service cria um token JWT. Os outros serviços só o verificam com a mesma chave
  (`JWT_SECRET` no `docker-compose.yml`), sem precisarem de perguntar ao users-service.
- **Chamadas entre serviços** (endpoints `/internal/...`, que o gateway não expõe):
  - posts → users: interesses e quem a pessoa segue (feed personalizado) e seguidores (notificar nova publicação);
  - interactions → posts: atualiza os totais de comentários/likes/estrelas de cada publicação;
  - posts / interactions → social: cria notificações.
- **Degradação graciosa**: se um serviço estiver em baixo, os outros continuam. Exemplos: sem users-service o feed
  aparece por popularidade em vez de personalizado; sem interactions-service a publicação abre na mesma
  (só os comentários dizem "indisponíveis"); o gateway devolve `503` em JSON em vez de rebentar.

### 2.6 Testar num telemóvel real (em vez do emulador)
1. Descobrir o IP do PC na rede (ex.: `192.168.1.50`): `hostname -I` (Linux) ou `ipconfig` (Windows).
2. App: `BASE_URL` = `http://192.168.1.50:8080/` e acrescentar o IP em `res/xml/network_security_config.xml`.
3. Backend: `PUBLIC_BASE_URL=http://192.168.1.50:8080 docker compose up --build` (para os links das fotos).
4. PC e telemóvel na mesma rede Wi-Fi.

### 2.7 Problemas comuns
- **`permission denied ... docker.sock`** (Linux): falta o passo `usermod -aG docker` + terminar sessão e voltar a entrar.
- **`usermod: group 'docker' does not exist`**: o Docker foi instalado pela loja do Ubuntu (Snap). Ver com `snap list docker`. Resolver:
  ```bash
  sudo addgroup --system docker
  sudo usermod -aG docker $USER
  sudo snap disable docker && sudo snap enable docker
  ```
  Depois **terminar sessão e voltar a entrar** (o `newgrp` não existe em algumas versões do Ubuntu).
  Com o Docker da Snap, o projeto tem de estar dentro da pasta pessoal (`/home/...`).
- **Erros estranhos de base de dados (`no such column`) ou contentores "Recreated"**: há restos de outro projeto Docker.
  O `docker-compose.yml` tem de começar com `name: trilhos` (já vem assim) para não se misturar com outros projetos.
- **`port is already allocated`**: outra coisa está a usar a porta 8080 (ou 8001-8006). Fechar essa app ou
  mudar a porta no `docker-compose.yml` (ex.: `"8081:80"`) e na `BASE_URL` da app.
- **A app diz "Sem ligação"**: o backend está a correr? http://localhost:8080/health abre no browser do PC?
  No emulador o endereço é `10.0.2.2`, não `localhost`.
- **Mudei o código de um serviço e não mudou nada**: correr `docker compose up --build`.
- **Ver se está tudo a correr**: `docker compose ps` → os 7 contentores (gateway + 6 serviços) devem estar `running`.
  Num serviço que reinicia sem parar, ver o erro com `docker compose logs nome-do-servico`.
- **O ▶ do Android Studio corre testes em vez da app**: na lista ao lado do botão ▶ escolher **`app`** (não `androidTest`).

---

## 3. Divisão do trabalho

### Pessoa A — Utilizadores
- **Backend**: `users-service/`, `docker-compose.yml` e `gateway/`.
- **App**: `AuthRepository`, `UserRepository`, `AuthViewModel`, `SessionViewModel`, `ProfileViewModel`,
  `ui/screens/auth/`, `ui/screens/profile/`, pesquisa de utilizadores em `ExploreScreen`.

### Pessoa B — Conteúdos
- **Backend**: `posts-service/` e `media-service/`.
- **App**: `PostRepository`, `FeedViewModel`, `ExploreViewModel`, `PublishViewModel`, parte de cima do detalhe,
  `ui/screens/feed/`, `ui/screens/explore/`, `ui/screens/post/`, `location/`, `media/`, `SyncWorker`, Room.

### Pessoa C — Social
- **Backend**: `interactions-service/`, `lists-service/` e `social-service/`.
- **App**: `InteractionRepository`, `ListRepository`, `SocialRepository`, `SocialViewModels.kt`, parte de baixo do
  `PostDetailScreen`, `ui/screens/social/`, `NotificationWorker`, `notifications/`, testes (`app/src/test`).

### O que falta fazer (procurem `TODO` no Android Studio: View › Tool Windows › TODO)
- B: fila de publicações offline; aviso de "offline" com o `ConnectivityObserver`; miniaturas em dados móveis; (opcional) preencher a distância da caminhada/corrida automaticamente com o GPS.
- C: ecrã com os posts de uma lista; ecrã de conversa; escolher o utilizador ao partilhar; abrir o post ao tocar na notificação.
- A: editar o perfil (`updateProfile` já existe no repositório e o endpoint `PUT /users/me` também).

### Contrato da API
Os endpoints e o JSON estão definidos em dois sítios que têm de bater certo:
- App: `data/remote/api/Apis.kt` e `data/remote/dto/`
- Backend: `main.py` de cada serviço (ver também `/docs`)

**Se mudarem um endpoint num lado, mudem no outro e avisem o grupo.**

### Regras para o Git (para não haver conflitos)
- Cada um trabalha num branch (`feature/utilizadores`, `feature/conteudos`, `feature/social`) e faz merge para `main` por Pull Request.
- Ficheiros partilhados (`Apis.kt`, `ServiceLocator.kt`, `AppNavGraph.kt`, `AppViewModelProvider.kt`,
  `docker-compose.yml`, `nginx.conf`, `backend/common/`): mudanças pequenas e avisar o grupo.
