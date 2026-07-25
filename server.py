from flask import Flask, request, jsonify
from flask_cors import CORS
import sqlite3
import random
import jwt
import datetime
import os

app = Flask(__name__)
CORS(app)

SECRET_KEY = 'pulsegram_secret_key_123'
DB_NAME = 'pulsegram.db'

# ---------- БАЗА ДАННЫХ ----------
def init_db():
    conn = sqlite3.connect(DB_NAME)
    c = conn.cursor()
    c.execute('''
        CREATE TABLE IF NOT EXISTS users (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            phone TEXT UNIQUE NOT NULL,
            password TEXT,
            name TEXT DEFAULT '',
            created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
    ''')
    c.execute('''
        CREATE TABLE IF NOT EXISTS verification_codes (
            phone TEXT PRIMARY KEY,
            code TEXT NOT NULL,
            expires_at TIMESTAMP
        )
    ''')
    c.execute('''
        CREATE TABLE IF NOT EXISTS messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            sender_id INTEGER NOT NULL,
            sender_name TEXT DEFAULT '',
            text TEXT NOT NULL,
            timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        )
    ''')
    conn.commit()
    conn.close()

# ---------- РЕГИСТРАЦИЯ ----------
@app.route('/register', methods=['POST'])
def register():
    data = request.json
    phone = data.get('phone')
    password = data.get('password')
    name = data.get('name', '')

    if not phone or not password:
        return jsonify({'error': 'Телефон и пароль обязательны'}), 400

    conn = sqlite3.connect(DB_NAME)
    c = conn.cursor()

    try:
        c.execute('INSERT INTO users (phone, password, name) VALUES (?, ?, ?)',
                  (phone, password, name))
        conn.commit()
        return jsonify({'message': 'Пользователь зарегистрирован'}), 201
    except sqlite3.IntegrityError:
        return jsonify({'error': 'Такой телефон уже зарегистрирован'}), 400
    finally:
        conn.close()

# ---------- ВХОД ----------
@app.route('/login', methods=['POST'])
def login():
    data = request.json
    phone = data.get('phone')
    password = data.get('password')

    if not phone or not password:
        return jsonify({'error': 'Телефон и пароль обязательны'}), 400

    conn = sqlite3.connect(DB_NAME)
    c = conn.cursor()
    c.execute('SELECT id, name FROM users WHERE phone=? AND password=?', (phone, password))
    user = c.fetchone()
    conn.close()

    if user:
        token = jwt.encode({
            'user_id': user[0],
            'phone': phone,
            'exp': datetime.datetime.utcnow() + datetime.timedelta(days=30)
        }, SECRET_KEY, algorithm='HS256')
        return jsonify({'token': token, 'user_id': user[0], 'name': user[1]}), 200
    else:
        return jsonify({'error': 'Неверный телефон или пароль'}), 401

# ---------- ОТПРАВКА КОДА ПОДТВЕРЖДЕНИЯ ----------
@app.route('/send_code', methods=['POST'])
def send_code():
    data = request.json
    phone = data.get('phone')

    if not phone:
        return jsonify({'error': 'Телефон обязателен'}), 400

    code = str(random.randint(1000, 9999))
    expires = (datetime.datetime.utcnow() + datetime.timedelta(minutes=5)).isoformat()

    conn = sqlite3.connect(DB_NAME)
    c = conn.cursor()
    c.execute('REPLACE INTO verification_codes (phone, code, expires_at) VALUES (?, ?, ?)',
              (phone, code, expires))
    conn.commit()
    conn.close()

    print(f'[SMS] Код для {phone}: {code}')
    return jsonify({'message': 'Код отправлен', 'code': code}), 200

# ---------- ОТПРАВКА СООБЩЕНИЯ ----------
@app.route('/send_message', methods=['POST'])
def send_message():
    data = request.json
    token = request.headers.get('Authorization', '').replace('Bearer ', '')

    if not token:
        return jsonify({'error': 'Требуется авторизация'}), 401

    try:
        user_data = jwt.decode(token, SECRET_KEY, algorithms=['HS256'])
        user_id = user_data['user_id']
    except:
        return jsonify({'error': 'Неверный токен'}), 401

    text = data.get('text', '').strip()
    if not text:
        return jsonify({'error': 'Текст сообщения обязателен'}), 400

    name = data.get('name', '')

    conn = sqlite3.connect(DB_NAME)
    c = conn.cursor()
    c.execute('INSERT INTO messages (sender_id, sender_name, text) VALUES (?, ?, ?)',
              (user_id, name, text))
    conn.commit()
    message_id = c.lastrowid
    conn.close()

    return jsonify({'message': 'Сообщение отправлено', 'id': message_id}), 201

# ---------- ПОЛУЧЕНИЕ СООБЩЕНИЙ ----------
@app.route('/get_messages', methods=['GET'])
def get_messages():
    token = request.headers.get('Authorization', '').replace('Bearer ', '')

    if not token:
        return jsonify({'error': 'Требуется авторизация'}), 401

    try:
        jwt.decode(token, SECRET_KEY, algorithms=['HS256'])
    except:
        return jsonify({'error': 'Неверный токен'}), 401

    conn = sqlite3.connect(DB_NAME)
    c = conn.cursor()
    c.execute('SELECT id, sender_id, sender_name, text, timestamp FROM messages ORDER BY timestamp ASC')
    messages = [{
        'id': row[0],
        'sender_id': row[1],
        'sender_name': row[2],
        'text': row[3],
        'timestamp': row[4]
    } for row in c.fetchall()]
    conn.close()

    return jsonify({'messages': messages}), 200

# ---------- ПОЛУЧЕНИЕ ПОЛЬЗОВАТЕЛЕЙ ----------
@app.route('/get_users', methods=['GET'])
def get_users():
    token = request.headers.get('Authorization', '').replace('Bearer ', '')

    if not token:
        return jsonify({'error': 'Требуется авторизация'}), 401

    try:
        jwt.decode(token, SECRET_KEY, algorithms=['HS256'])
    except:
        return jsonify({'error': 'Неверный токен'}), 401

    conn = sqlite3.connect(DB_NAME)
    c = conn.cursor()
    c.execute('SELECT id, name, phone FROM users ORDER BY name ASC')
    users = [{'id': row[0], 'name': row[1], 'phone': row[2]} for row in c.fetchall()]
    conn.close()

    return jsonify({'users': users}), 200

# ---------- ЗАПУСК ----------
if __name__ == '__main__':
    init_db()
    port = int(os.environ.get('PORT', 5000))
    app.run(host='0.0.0.0', port=port, debug=False)
