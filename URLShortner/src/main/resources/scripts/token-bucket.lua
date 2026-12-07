local key = KEYS[1]
local capacity = tonumber(ARGV[1])
local refill = tonumber(ARGV[2])
local period = tonumber(ARGV[3])

local time = redis.call('TIME')
local now = tonumber(time[1]) * 1000
          + math.floor(tonumber(time[2]) / 1000)

local maxUnits = capacity * period

local values = redis.call(
    'HMGET', key, 'tokens', 'last_ms'
)

local tokens = tonumber(values[1]) or maxUnits
local last = tonumber(values[2]) or now

local elapsed = math.max(0, now - last)

tokens = math.min(
    maxUnits,
    tokens + elapsed * refill
)

local allowed = 0
local retryMs = 0

if tokens >= period then
    tokens = tokens - period
    allowed = 1
else
    retryMs = math.ceil(
        (period - tokens) / refill
    )
end

redis.call(
    'HSET', key,
    'tokens', tokens,
    'last_ms', now
)

local ttlMs = math.ceil(
    capacity * period / refill
)

redis.call('PEXPIRE', key, ttlMs)

local remaining = math.floor(tokens / period)

return { allowed, retryMs, remaining }
