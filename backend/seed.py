"""
Enche o backend com dados de exemplo (utilizadores, publicações, comentários, avaliações).
Correr DEPOIS de "docker compose up", a partir da pasta backend:

    python3 seed.py                       (usa http://localhost:8080)
    python3 seed.py http://localhost:8080

Só usa a biblioteca padrão do Python, não é preciso instalar nada.
Pode ser corrido várias vezes: se os utilizadores já existirem, faz login em vez de registar.
"""
import json
import sys
import urllib.error
import urllib.request

GATEWAY = (sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080").rstrip("/")
PASSWORD = "1234"


def request(method, path, body=None, token=None):
    req = urllib.request.Request(GATEWAY + path, method=method,
                                 data=json.dumps(body).encode() if body is not None else None)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    with urllib.request.urlopen(req, timeout=10) as res:
        raw = res.read()
        return json.loads(raw) if raw else None


def get_or_create_user(username, description, interests):
    try:
        return request("POST", "/auth/register", {"username": username, "password": PASSWORD,
                                                  "description": description, "interests": interests})
    except urllib.error.HTTPError as error:
        if error.code == 409:   # já existe -> login
            return request("POST", "/auth/login", {"username": username, "password": PASSWORD})
        raise


USERS = [
    ("andre", "Caminhadas ao fim de semana no Norte.", ["MONTANHA", "TRILHO"]),
    ("marta", "Praias e pôr do sol.", ["PRAIA", "NATUREZA"]),
    ("rui", "Cidades, monumentos e boa comida.", ["CIDADE", "MONUMENTO"]),
]

POSTS = [
    # autor, título, descrição, categoria, tipo, foto, lat, lon, distância (m), tempo (s)
    ("andre", "Trilho dos Currais", "Subida dura mas a vista compensa.", "TRILHO", "CAMINHADA", "geres", 41.73, -8.15, 8200.0, 9930),
    ("marta", "Praia da Ursa", "Melhor pôr do sol de Sintra.", "PRAIA", "FOTO", "ursa", 38.79, -9.49, None, None),
    ("rui", "Torre dos Clérigos", "Vale a pena subir ao fim da tarde.", "MONUMENTO", "FOTO", "clerigos", 41.1458, -8.6145, None, None),
    ("andre", "Miradouro da Pedra Bela", "Vista sobre a albufeira da Caniçada.", "MONTANHA", "MIRADOURO", "pedrabela", 41.70, -8.16, None, None),
    ("marta", "Passadiços do Paiva", "Ir cedo para evitar filas.", "NATUREZA", "CAMINHADA", "paiva", 40.98, -8.23, 8700.0, 8100),
    ("rui", "Ribeira do Porto", "Passeio à beira-rio ao fim do dia.", "CIDADE", "FOTO", "ribeira", 41.1406, -8.6110, None, None),
    ("andre", "Corrida na marginal", "10 km a abrir o dia.", "CIDADE", "CORRIDA", "marginal", 41.18, -8.69, 10000.0, 2750),
]


LOCATIONS = {
    "Trilho dos Currais": "Gerês, Portugal",
    "Praia da Ursa": "Sintra, Portugal",
    "Torre dos Clérigos": "Porto, Portugal",
    "Miradouro da Pedra Bela": "Terras de Bouro, Portugal",
    "Passadiços do Paiva": "Arouca, Portugal",
    "Ribeira do Porto": "Porto, Portugal",
    "Corrida na marginal": "Matosinhos, Portugal",
}


def main():
    print(f"A usar o gateway em {GATEWAY}")
    try:
        request("GET", "/health")
    except Exception as error:   # noqa: BLE001
        sys.exit(f"Não consegui ligar ao gateway ({error}). O 'docker compose up' está a correr?")

    sessions = {}
    for username, description, interests in USERS:
        auth = get_or_create_user(username, description, interests)
        sessions[username] = {"token": auth["token"], "id": auth["user"]["id"]}
        print(f"  utilizador @{username} ok")

    # Quem segue quem
    for follower, followed in [("andre", "marta"), ("marta", "andre"), ("marta", "rui"), ("rui", "andre")]:
        request("POST", f"/users/{sessions[followed]['id']}/follow", token=sessions[follower]["token"])

    existing = {p["title"] for p in request("GET", "/posts")}
    created = []
    for author, title, description, category, ptype, seed, lat, lon, distance, duration in POSTS:
        if title in existing:
            continue
        post = request("POST", "/posts", {
            "title": title, "description": description, "category": category, "type": ptype,
            "photo_url": f"https://picsum.photos/seed/{seed}/800/600",
            "latitude": lat, "longitude": lon, "location_name": LOCATIONS.get(title),
            "distance_meters": distance, "duration_seconds": duration,
        }, token=sessions[author]["token"])
        created.append(post)
        print(f"  publicação \"{title}\" ok")

    # Algumas interações (comentários, estrelas, likes) nas publicações novas
    others = {"andre": ["marta", "rui"], "marta": ["andre", "rui"], "rui": ["andre", "marta"]}
    for i, post in enumerate(created):
        for j, username in enumerate(others[post["author_username"]]):
            token = sessions[username]["token"]
            request("PUT", f"/interactions/posts/{post['id']}/rating", {"stars": 5 - (i + j) % 3}, token=token)
            request("POST", f"/interactions/posts/{post['id']}/like", token=token)
            request("POST", f"/posts/{post['id']}/view", token=token)   # 1 visualização por utilizador
        request("POST", f"/interactions/posts/{post['id']}/comments", {"text": "Que sítio incrível!"},
                token=sessions[others[post["author_username"]][0]]["token"])

    request("POST", "/lists", {"name": "Para visitar no verão"}, token=sessions["andre"]["token"])
    print(f"\nFeito! Login na app com andre / marta / rui e a password {PASSWORD}.")


if __name__ == "__main__":
    main()
