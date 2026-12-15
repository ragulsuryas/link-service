-- Token bucket rate limiter. Runs inside Redis as one atomic step, so many app instances can share it.
--
-- KEYS[1]  the bucket (one per client)
-- ARGV[1]  capacity: the most tokens the bucket can hold (also the allowed burst)
-- ARGV[2]  refill rate, in tokens per second
--
-- Returns { allowed (1 or 0), seconds to wait before trying again }

local capacity = tonumber(ARGV[1])
local refill_per_second = tonumber(ARGV[2])

-- Use Redis's own clock, so all app instances agree on the time
local time = redis.call('TIME')
local now_ms = time[1] * 1000 + math.floor(time[2] / 1000)

local bucket = redis.call('HMGET', KEYS[1], 'tokens', 'updated_ms')
local tokens = tonumber(bucket[1])
local updated_ms = tonumber(bucket[2])

-- A client we have not seen yet starts with a full bucket
if tokens == nil then
    tokens = capacity
    updated_ms = now_ms
end

-- Add the tokens earned since the last request
local elapsed_ms = math.max(0, now_ms - updated_ms)
tokens = math.min(capacity, tokens + elapsed_ms * refill_per_second / 1000)

-- Spend one token if there is one
local allowed = 0
if tokens >= 1 then
    tokens = tokens - 1
    allowed = 1
end

redis.call('HSET', KEYS[1], 'tokens', tokens, 'updated_ms', now_ms)

-- Forget idle clients: after the time needed to fill the bucket again, it is the same as a new one
redis.call('PEXPIRE', KEYS[1], math.ceil(capacity / refill_per_second * 1000) + 1000)

local retry_after_seconds = 0
if allowed == 0 then
    retry_after_seconds = math.ceil((1 - tokens) / refill_per_second)
end

return { allowed, retry_after_seconds }
