#!/bin/bash
# Rejoue un evenement Kafka deja publie (meme eventId, meme cle) pour verifier l'idempotence.
# Usage : ./scripts/replay-event.sh <reference> [topic]     (topic par defaut : credit.decided)
REF=$1; TOPIC=${2:-credit.decided}
[ -z "$REF" ] && { echo "usage: $0 <reference> [topic]"; exit 1; }
KAFKA="docker exec -i ebank-kafka /opt/kafka/bin"
LINE=$(docker exec ebank-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic "$TOPIC" --from-beginning --timeout-ms 6000 \
  --property print.key=true --property key.separator='|' 2>/dev/null | grep "^$REF|" | tail -1)
[ -z "$LINE" ] && { echo "Aucun evenement trouve pour $REF sur $TOPIC"; exit 1; }
echo "Rejeu de : $LINE"
echo "$LINE" | $KAFKA/kafka-console-producer.sh --bootstrap-server localhost:9092 --topic "$TOPIC" \
  --property parse.key=true --property key.separator='|'
echo "Evenement rejoue."
