cd "$(dirname "$0")/../pocket"
S=../suit-yourself/runs
timeout 100 ./gradlew :suit-yourself:shotsClasses --console=plain 2>&1 | grep -a "error:\|BUILD FAILED" -A3
for part in ${@:-mirror scopes}; do
    mkdir -p $S/shots-$part
    rm -rf $S/shots-$part/screenshots
    (timeout 170 ./gradlew :suit-yourself:run${part^}Shots --console=plain > $S/shots-$part/out.txt 2>&1) &
done
wait
for part in ${@:-mirror scopes}; do
    echo "== $part: $(grep -ac 'SHOTS PASS' $S/shots-$part/out.txt) pass, $(grep -ac 'SHOTS FAIL' $S/shots-$part/out.txt) fail, $(grep -ac 'SHOTS END' $S/shots-$part/out.txt) end"
    grep -a "SHOTS FAIL\|Caused\|/FATAL\]\|suityourself.*ERROR\|went wrong" -A1 $S/shots-$part/out.txt | cut -c1-330 | head -40
done
