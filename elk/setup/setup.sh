#!/bin/sh
# One-shot: sets the kibana_system password and creates a write-only user for Logstash.
set -e
ES=http://elasticsearch:9200
AUTH="elastic:${ELASTIC_PASSWORD}"

echo "Waiting for Elasticsearch..."
until curl -s -u "$AUTH" "$ES/_cluster/health" | grep -q '"status"'; do sleep 2; done

echo "Setting kibana_system password"
curl -sf -u "$AUTH" -X POST "$ES/_security/user/kibana_system/_password" \
  -H 'Content-Type: application/json' -d "{\"password\":\"${KIBANA_SYSTEM_PASSWORD}\"}"

echo "Creating logstash_writer role"
curl -sf -u "$AUTH" -X PUT "$ES/_security/role/logstash_writer" \
  -H 'Content-Type: application/json' -d '{
    "cluster": ["monitor", "manage_index_templates", "manage_ilm"],
    "indices": [{
      "names": ["user-management-logs-*"],
      "privileges": ["write", "create", "create_index", "manage", "manage_ilm", "auto_configure"]
    }]
  }'

echo "Creating logstash_internal user"
curl -sf -u "$AUTH" -X PUT "$ES/_security/user/logstash_internal" \
  -H 'Content-Type: application/json' \
  -d "{\"password\":\"${LOGSTASH_INTERNAL_PASSWORD}\",\"roles\":[\"logstash_writer\"]}"

echo "Setup done"
