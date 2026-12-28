i=0
say(){ espeak-ng -v "$1" -s "$2" -p "$3" -w "$4.wav" "$5"; ffmpeg -loglevel error -y -i "$4.wav" -ar 16000 -ac 1 "$4.s16.wav"; }
# positives: name in various voices
for v in ar ar+m1 ar+m2 ar+m3 ar+f1 ar+f2 ar+m4 ar+f3; do for sp in 130 160 190; do for p in 35 55; do say $v $sp $p "pos_${v}_${sp}_${p}" "ريان"; done; done; done
# name + command
for v in ar ar+m3 ar+f2; do say $v 160 50 "posc_$v" "ريان شغل الفلاش"; done
# negatives: everyday words and sentences
n=0
while read -r line; do for v in ar ar+m3 ar+f2; do n=$((n+1)); say $v 165 50 "neg_$n" "$line"; done; done <<'W'
رمان
ريم
بيان
ديان
اليوم
شلونك
وين رايح
هلا والله
زين
رايح
ريال
حيوان
ميزان
عنوان
رنان
شنو تريد تاكل
روح جيب الماي
السلام عليكم
يا ريت
اذان
W
