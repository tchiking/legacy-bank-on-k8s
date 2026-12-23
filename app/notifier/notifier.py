"""Reads transfer events from the Kafka topic "transfers" and logs one line per event."""

import json
import logging
import os
import signal
import sys
from decimal import Decimal

from confluent_kafka import Consumer, KafkaException

TOPIC = "transfers"
GROUP_ID = "notifier"

log = logging.getLogger("notifier")


def describe(raw):
    """Turns one event's JSON into one log line. Raises ValueError, KeyError or TypeError if it can't."""
    event = json.loads(raw, parse_float=Decimal)  # Decimal: keep amounts exact
    return (
        f"transfer {event['transferId']}: {event['amount']} "
        f"from account {event['from']} to account {event['to']} at {event['createdAt']}"
    )


def main():
    logging.basicConfig(
        level=logging.INFO,
        format="%(asctime)s %(levelname)s %(message)s",
        stream=sys.stdout,
    )

    bootstrap = os.environ.get("KAFKA_BOOTSTRAP")
    if not bootstrap:
        log.error("environment variable KAFKA_BOOTSTRAP is not set")
        return 2

    consumer = Consumer({
        "bootstrap.servers": bootstrap,
        "group.id": GROUP_ID,
        "auto.offset.reset": "earliest",  # a new group starts from the oldest event, not only new ones
    })

    running = True

    def stop(signum, _frame):
        nonlocal running
        log.info("got %s, stopping", signal.Signals(signum).name)
        running = False

    signal.signal(signal.SIGTERM, stop)  # what Kubernetes sends before killing the pod
    signal.signal(signal.SIGINT, stop)

    consumer.subscribe([TOPIC])
    log.info("reading topic %s from %s as group %s", TOPIC, bootstrap, GROUP_ID)
    try:
        while running:
            msg = consumer.poll(1.0)
            if msg is None:
                continue
            if msg.error():
                if msg.error().fatal():
                    raise KafkaException(msg.error())
                log.warning("kafka: %s", msg.error())
                continue
            try:
                log.info(describe(msg.value()))
            except (ValueError, KeyError, TypeError) as err:
                log.warning("unreadable event at %s[%d]@%d (%s): %r",
                            msg.topic(), msg.partition(), msg.offset(), err, msg.value())
    finally:
        consumer.close()  # commits offsets and leaves the group cleanly
    return 0


if __name__ == "__main__":
    sys.exit(main())
