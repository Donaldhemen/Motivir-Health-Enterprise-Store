-- Sample products for dev and staging environments only.
INSERT INTO products (name, description, price, stock, image_url, category_id, sku, active)
VALUES
    (
        'Motivir ProDeep Percussive Fascial Gun',
        'Quiet brushless deep-tissue percussion massager with 6 attachment heads and 5 speed levels for post-workout recovery.',
        65000.00,
        24,
        '/images/sample-fascial-gun.jpg',
        (SELECT id FROM categories WHERE name = 'Fascial guns'),
        'MHE-FG-001',
        TRUE
    ),
    (
        'Motivir Mini Pocket Fascial Gun',
        'Compact travel-ready percussion massager with USB-C fast charging and 4 intensity settings.',
        38500.00,
        15,
        '/images/sample-mini-gun.jpg',
        (SELECT id FROM categories WHERE name = 'Fascial guns'),
        'MHE-FG-002',
        TRUE
    ),
    (
        'Motivir Dual-Channel TENS Pulse Massager',
        'Electronic pulse therapy unit with 12 pre-set relief modes for shoulders, lower back, and knees.',
        28000.00,
        30,
        '/images/sample-pulse-massager.jpg',
        (SELECT id FROM categories WHERE name = 'Pulse massagers'),
        'MHE-PM-001',
        TRUE
    ),
    (
        'Motivir CalmView Heated Eye Massager',
        'Air compression, gentle temple vibration, and 42C warm compress for screen fatigue and tension relief.',
        42000.00,
        12,
        '/images/sample-eye-massager.jpg',
        (SELECT id FROM categories WHERE name = 'Eye massagers'),
        'MHE-EM-001',
        TRUE
    ),
    (
        'Motivir Shiatsu Warm Foot Massager',
        'Deep kneading shiatsu rollers with optional soothing heat and washable breathable foot sleeves.',
        79000.00,
        8,
        '/images/sample-foot-massager.jpg',
        (SELECT id FROM categories WHERE name = 'Foot massagers'),
        'MHE-FM-001',
        TRUE
    ),
    (
        'Motivir Zero-Gravity Robotic Massage Chair',
        'Full-body SL-track robotic massage chair with zero-gravity recline, calf compression, and Bluetooth audio.',
        950000.00,
        3,
        '/images/sample-massage-chair.jpg',
        (SELECT id FROM categories WHERE name = 'Robotic massage chairs'),
        'MHE-MC-001',
        TRUE
    );

