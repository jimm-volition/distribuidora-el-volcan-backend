"""Prueba integral del sistema completo a traves del gateway (44 comprobaciones).
Uso, desde la carpeta del backend y con una base recien creada:
    docker compose down -v ; docker compose up --build -d
    python pruebas/integracion.py
Detiene y vuelve a levantar Catalogo para comprobar la tolerancia a fallos."""
import json,urllib.request as u,subprocess,sys,time
from concurrent.futures import ThreadPoolExecutor as T
sys.stdout.reconfigure(encoding="utf8")
G="http://localhost:8080"
def r(m,p,b=None,t=None,base=G,h={}):
    q=u.Request(base+p,method=m,data=json.dumps(b).encode() if b is not None else None,headers={"Content-Type":"application/json",**({"Authorization":"Bearer "+t} if t else {}),**h})
    try: x=u.urlopen(q,timeout=60); c=x.status
    except u.HTTPError as e: x=e; c=e.code
    d=x.read()
    try: d=json.loads(d)
    except Exception: d=d[:80]
    return c,d
ok=0;bad=0
def chk(n,got,exp):
    global ok,bad
    s=got==exp; ok+=s; bad+=not s
    print("OK  " if s else "MAL ",n,"" if s else f"-> {got} (esperado {exp})")
tok=lambda c,p:r("POST","/api/v1/auth/login",{"correo":c,"password":p})[1]["token"]
A=tok("admin@volcan.cl","Admin1234");V=tok("vendedor@volcan.cl","Vendedor1");C=tok("cliente@volcan.cl","Cliente123")
st=lambda c="CL004":r("GET","/api/v1/productos/"+c)[1]["stock"]
ped=lambda n,c="CL004",tp="RESIDENCIAL":{"nombreCliente":"Ana","direccion":"Las Rosas 1","comuna":"Chillán","telefono":"+56912345678","indicaciones":"Portón rojo","formaPago":"EFECTIVO","tipoPrecio":tp,"detalles":[{"codigoProducto":c,"cantidad":n}]}
chk("14 productos publicos",len(r("GET","/api/v1/productos")[1]),14)
chk("boletas sin token",r("GET","/api/v1/boletas")[0],401)
chk("vendedor no crea producto",r("POST","/api/v1/categorias",{"nombre":"X"},V)[0],403)
c,cat=r("POST","/api/v1/categorias",{"nombre":"Prueba"},A); chk("admin crea categoria",c,201)
P={"codigo":"ZZ1","nombre":"Prueba","unidad":"Unidad","precioResidencial":100,"precioComercial":90,"stock":10,"categoriaId":cat["id"]}
chk("admin crea producto",r("POST","/api/v1/productos",P,A)[0],201)
chk("admin edita producto",r("PUT","/api/v1/productos/ZZ1",{**P,"precioResidencial":150},A)[0],200)
c,b=r("POST","/api/v1/boletas",ped(3,"ZZ1"),C); chk("crear boleta",(c,b["total"],b["telefono"],b["formaPago"]),(201,450,"+56912345678","EFECTIVO")); chk("sin telefono",r("POST","/api/v1/boletas",{**ped(1,"ZZ1"),"telefono":""},C)[0],400); chk("stock baja",st("ZZ1"),7)
c,e=r("POST","/api/v1/boletas",ped(99,"ZZ1"),C); chk("sin stock",c,409); print("    ",e["mensaje"]); chk("stock intacto",st("ZZ1"),7)
mix=ped(1,"ZZ1"); mix["detalles"].append({"codigoProducto":"NOEXISTE","cantidad":1})
chk("pedido con producto inexistente",r("POST","/api/v1/boletas",mix,C)[0],404); chk("sin descuento parcial",st("ZZ1"),7)
chk("vendedor no crea boleta",r("POST","/api/v1/boletas",ped(1),V)[0],403)
chk("vendedor ve boletas",r("GET","/api/v1/boletas",t=V)[0],200)
E="/api/v1/boletas/%s/estado"%b["id"]
chk("cliente no cambia estado",r("PUT",E,{"estado":"CANCELADA"},C)[0],403)
print("-- Catalogo caido")
subprocess.run(["docker","compose","stop","catalogo"],capture_output=True)
chk("crear -> 503",r("POST","/api/v1/boletas",ped(1,"ZZ1"),C)[0],503)
chk("cancelar -> 503",r("PUT",E,{"estado":"CANCELADA"},A)[0],503)
chk("la boleta sigue RECIBIDA",r("GET",f"/api/v1/boletas/{b['id']}",t=C)[1]["estado"],"RECIBIDA")
chk("productos -> 503",r("GET","/api/v1/productos")[0],503)
chk("boletas siguen disponibles",r("GET","/api/v1/boletas",t=C)[0],200)
subprocess.run(["docker","compose","start","catalogo"],capture_output=True)
for _ in range(40):
    if r("GET","/api/v1/productos")[0]==200: break
    time.sleep(1)
chk("cancelar ahora",r("PUT",E,{"estado":"CANCELADA"},A)[0],200); chk("stock devuelto",st("ZZ1"),10)
chk("cancelar otra vez",r("PUT",E,{"estado":"CANCELADA"},A)[0],200); chk("no se devuelve doble",st("ZZ1"),10)
with T(15) as x: cs=list(x.map(lambda _:r("POST","/api/v1/boletas",ped(1,"ZZ1"),C)[0],range(15)))
chk("15 pedidos simultaneos, stock 10",(cs.count(201),cs.count(409)),(10,5)); chk("stock 0",st("ZZ1"),0)
print("-- Seguridad interna")
I="/internal/v1/reservas"; body={"referencia":"x","items":[{"codigo":"CL001","cantidad":1}]}
chk("gateway no publica interno",r("POST",I,body,A)[0],404)
chk("directo sin clave",r("POST",I,body,base="http://localhost:8083")[0],401)
chk("directo con JWT admin",r("POST",I,body,A,base="http://localhost:8083")[0],403)
print("-- Contacto")
m={"nombre":"Ana","correo":"ana@example.com","asunto":"COBERTURA","mensaje":"¿Llegan a San Carlos?"}
c,d=r("POST","/api/v1/contactos",m); chk("enviar",c,201)
chk("invalido",r("POST","/api/v1/contactos",{**m,"mensaje":"corto"})[0],400)
chk("cliente no lista",r("GET","/api/v1/contactos",t=C)[0],403)
chk("vendedor no lista",r("GET","/api/v1/contactos",t=V)[0],403)
chk("admin lista",r("GET","/api/v1/contactos",t=A)[1][0]["mensaje"],m["mensaje"])
chk("admin marca",r("PUT",f"/api/v1/contactos/{d['id']}/estado",{"estado":"RESPONDIDO"},A)[1]["estado"],"RESPONDIDO")
chk("admin elimina",r("DELETE",f"/api/v1/contactos/{d['id']}",t=A)[0],204)
print("-- Docs y CORS")
for s in("auth","catalogo","pedidos","contacto"):
    c,d=r("GET","/docs/"+s); chk("docs "+s,(c,d["servers"][0]["url"]),(200,"/"))
chk("swagger ui",r("GET","/swagger-ui.html")[0],200)
chk("login con Origin React",r("POST","/api/v1/auth/login",{"correo":"cliente@volcan.cl","password":"Cliente123"},h={"Origin":"http://localhost:5173"})[0],200)
chk("desactivar producto",r("DELETE","/api/v1/productos/ZZ1",t=A)[0],204)
print(f"\n{ok} OK, {bad} MAL")
