# notifier

Reads the Kafka topic `transfers` and logs one line per event:

```
2026-12-20 10:15:30,500 INFO transfer 42: 25.00 from account 1 to account 2 at 2026-12-20T10:15:30.123456Z
```

## Run

```sh
pip install -r requirements.txt          # Python 3.9+
KAFKA_BOOTSTRAP=localhost:9092 python notifier.py
```

- Consumer group `notifier`. A new group starts at the oldest event in the topic.
- Stops cleanly on SIGTERM or Ctrl-C (commits offsets, leaves the group).
- A message that isn't a valid event is logged as a `WARNING` with its offset, then skipped.
- Exits with code 2 if `KAFKA_BOOTSTRAP` is not set.
- Create the topic before starting. Started before the topic exists, the consumer may not see the
  topic until its next metadata refresh (up to 5 minutes by default).
