"""Servidor Xtream falso para os testes automáticos (o emulador acessa em http://10.0.2.2:8765)."""
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

HLS = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
MP4 = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"

live_cats = [{"category_id": str(i), "category_name": n} for i, n in enumerate(["CANAIS | ABERTOS", "CANAIS | ESPORTES", "CANAIS | GLOBO REGIONAIS"], 1)]
live = [{"num": i, "name": f"Canal Xtream {i} {'GLOBO INTER TV CENTRO AMÉRICA FHD' if i % 7 == 0 else 'HD'}",
         "stream_id": 1000 + i, "stream_icon": "", "epg_channel_id": "", "category_id": str(1 + i % 3)} for i in range(1, 61)]
vod_cats = [{"category_id": "10", "category_name": "FILMES | AÇÃO"}, {"category_id": "11", "category_name": "FILMES | DRAMA"}]
vod = [{"name": f"Filme Xtream {i} ({2000 + i})", "stream_id": 5000 + i, "stream_icon": "", "category_id": "10" if i % 2 else "11",
        "container_extension": "mp4"} for i in range(1, 41)]
ser_cats = [{"category_id": "20", "category_name": "SÉRIES | NETFLIX"}]
series = [{"name": f"Série Xtream {i}", "series_id": 9000 + i, "cover": "", "category_id": "20"} for i in range(1, 16)]


def series_info(sid):
    eps = {}
    for s in (1, 2):
        eps[str(s)] = [{"id": f"{sid}{s}{e}", "episode_num": e, "title": f"Série S{s:02d}E{e:02d} - Episódio {e}",
                        "container_extension": "mp4", "season": s, "info": {"movie_image": ""}} for e in range(1, 7)]
    return {"info": {"name": "x"}, "episodes": eps}


class H(BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def send(self, code, body, ctype="application/json"):
        data = body.encode() if isinstance(body, str) else body
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        u = urlparse(self.path)
        q = {k: v[0] for k, v in parse_qs(u.query).items()}
        # Os streams redirecionam para vídeos públicos de teste.
        if u.path.startswith(("/live/", "/movie/", "/series/")):
            self.send_response(302)
            self.send_header("Location", HLS if u.path.startswith("/live/") else MP4)
            self.end_headers()
            return
        if u.path.endswith("player_api.php"):
            a = q.get("action", "")
            data = {"get_live_categories": live_cats, "get_live_streams": live, "get_vod_categories": vod_cats,
                    "get_vod_streams": vod, "get_series_categories": ser_cats, "get_series": series}.get(a)
            if a == "get_series_info":
                data = series_info(q.get("series_id", "1"))
            if data is None:
                data = {"user_info": {"auth": 1}}
            return self.send(200, json.dumps(data))
        if u.path.endswith("xmltv.php"):
            return self.send(200, "<?xml version='1.0'?><tv></tv>", "application/xml")
        self.send(404, "{}")


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", 8765), H).serve_forever()
