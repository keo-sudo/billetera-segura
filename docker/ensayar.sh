# Enciende la app con una base temporal, la usa un poco y guarda app.aot.
# Las claves son de mentira: existen solo mientras se construye la imagen.
set -e
service postgresql start
su postgres -c "psql -q -c \"CREATE ROLE ensayo LOGIN PASSWORD 'ensayo'\" -c 'CREATE DATABASE ensayo OWNER ensayo'"

export SPRING_PROFILES_ACTIVE=publica PORT=8081
export DB_URL=jdbc:postgresql://localhost:5432/ensayo DB_USUARIO=ensayo DB_PASSWORD=ensayo
export JWT_SECRET=clave-de-mentira-solo-para-el-ensayo-del-build
export COMPROBANTE_SECRET=otra-clave-de-mentira-solo-para-el-ensayo-del-build

java @java.opciones -XX:AOTCacheOutput=app.aot -jar app.jar &
app=$!

curl -s -o /dev/null --retry 60 --retry-delay 1 --retry-connrefused --fail http://localhost:8081/api/demo
curl -s -o /dev/null http://localhost:8081/actuator/health
token=$(curl -s --fail -X POST http://localhost:8081/api/demo | sed 's/.*"token":"\([^"]*\)".*/\1/')
for ruta in cuentas/mia demo/mia pin guardian; do
  curl -s -o /dev/null -H "Authorization: Bearer $token" "http://localhost:8081/api/$ruta"
done

# Al apagarse, Java escribe la cache
kill $app
wait $app || true
test -s app.aot
