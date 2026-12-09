<?php
// PHP 7.4+, ext-curl. Configuration is shared with the former Logos AI assistant.
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');

function failRequest($code, $message) {
    http_response_code($code);
    echo json_encode(['error' => $message], JSON_UNESCAPED_UNICODE);
    exit;
}

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    header('Allow: POST');
    failRequest(405, 'Отправьте вопрос со страницы билета.');
}
if (strtolower(trim(explode(';', $_SERVER['CONTENT_TYPE'] ?? '')[0])) !== 'application/json') {
    failRequest(415, 'Нужен запрос в формате JSON.');
}
$raw = file_get_contents('php://input', false, null, 0, 16385);
$input = json_decode($raw, true);
if (strlen($raw) > 16384 || !is_array($input)) failRequest(400, 'Некорректный запрос.');
$t = $input['ticket'] ?? null;
$q = $input['question'] ?? null;
$m = $input['message'] ?? null;
if (!is_int($t) || !is_int($q) || !is_string($m) || !trim($m) || strlen($m) > 4000) {
    failRequest(400, 'Проверьте текст вопроса и номер билета.');
}
$tickets = json_decode(file_get_contents(__DIR__ . '/tickets.json'), true);
$item = $tickets[$t - 1][$q - 1] ?? null;
if (!$item) failRequest(400, 'Такого задания нет.');

$config = [];
foreach ([dirname(__DIR__, 2) . '/logos-ai-config.php', dirname(__DIR__) . '/api/ai-config.php'] as $file) {
    if (is_readable($file)) {
        $values = require $file;
        if (is_array($values)) $config = $values;
        break;
    }
}
$key = getenv('DEEPSEEK_API_KEY') ?: ($config['api_key'] ?? '');
if (!$key || !function_exists('curl_init')) failRequest(503, 'DeepSeek пока не подключён. Конспект и решение доступны в билете.');

// Reserve a request under one lock before contacting the paid upstream.
// Only counters and daily pseudonyms are kept; a failed upstream attempt counts.
$day = gmdate('Y-m-d');
$visitor = hash_hmac('sha256', $day . ($_SERVER['REMOTE_ADDR'] ?? ''), $key);
$file = sys_get_temp_dir() . '/logos-chem-' . substr(hash_hmac('sha256', __DIR__, $key), 0, 32);
$counter = fopen($file, 'c+');
if (!$counter || !flock($counter, LOCK_EX)) failRequest(503, 'Попробуйте позже.');
rewind($counter);
$stored = stream_get_contents($counter);
$counts = $stored === '' ? [] : json_decode($stored, true);
if (!is_array($counts)) failRequest(503, 'Помощник временно недоступен.');
if (($counts['day'] ?? '') !== $day) $counts = ['day' => $day, 'total' => 0, 'visitors' => []];
$used = $counts['visitors'][$visitor] ?? 0;
if ($used >= 12 || $counts['total'] >= 120) failRequest(429, 'Дневной лимит вопросов исчерпан. Можно продолжить по конспекту.');
$counts['visitors'][$visitor] = $used + 1;
$counts['total']++;
$encoded = json_encode($counts);
rewind($counter);
if (!ftruncate($counter, 0) || fwrite($counter, $encoded) !== strlen($encoded) || !fflush($counter)) {
    failRequest(503, 'Не удалось обработать запрос.');
}
fclose($counter);

$history = $input['history'] ?? [];
if (!is_array($history) || count($history) > 4) failRequest(400, 'Слишком длинная история.');
foreach ($history as $line) {
    if (!is_string($line) || strlen($line) > 1600) failRequest(400, 'Некорректная реплика.');
}
$payload = [
    'model' => getenv('CHEMISTRY_DEEPSEEK_MODEL') ?: 'deepseek-flash',
    'thinking' => ['type' => 'disabled'],
    'max_tokens' => 750,
    'messages' => [
        ['role' => 'system', 'content' => 'Ты преподаватель химии первого курса. Помогай только с учебной химией. Объясняй по-русски, короткими шагами, с единицами и формулами. Давай подсказку, если студент просит подсказку. Опасные реакции разбирай только теоретически.'],
        ['role' => 'user', 'content' => "Экзаменационное задание:\n" . $item['question'] . "\nКонспект:\n" . $item['answer'] . "\nПредыдущие реплики:\n" . implode("\n", $history) . "\nВопрос студента:\n" . trim($m)]
    ]
];
$ch = curl_init('https://api.deepseek.com/chat/completions');
curl_setopt_array($ch, [
    CURLOPT_POST => true, CURLOPT_RETURNTRANSFER => true, CURLOPT_CONNECTTIMEOUT => 5, CURLOPT_TIMEOUT => 40,
    CURLOPT_HTTPHEADER => ['Content-Type: application/json', 'Authorization: Bearer ' . $key],
    CURLOPT_POSTFIELDS => json_encode($payload, JSON_UNESCAPED_UNICODE)
]);
$result = curl_exec($ch);
$status = curl_getinfo($ch, CURLINFO_HTTP_CODE);
curl_close($ch);
$answer = json_decode((string)$result, true)['choices'][0]['message']['content'] ?? '';
if ($status !== 200 || !is_string($answer) || !trim($answer)) failRequest(502, 'DeepSeek сейчас не ответил. Попробуйте позже.');
echo json_encode(['answer' => $answer], JSON_UNESCAPED_UNICODE);

