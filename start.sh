#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
exec bash security/launch.sh start
